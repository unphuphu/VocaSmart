package com.vocasmart.chat;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import tools.jackson.databind.json.JsonMapper;

import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.ChatContext;
import com.vocasmart.ai.gateway.ChatStreamListener;
import com.vocasmart.ai.usage.AiCostGuard;
import com.vocasmart.ai.usage.AiQuotaKind;
import com.vocasmart.ai.usage.AiQuotaService;
import com.vocasmart.ai.usage.AiQuotaTicket;
import com.vocasmart.chat.dto.CorrectionResponse;
import com.vocasmart.chat.dto.SuggestionResponse;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.domain.chat.SuggestionStreamFilter;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;

/**
 * Gửi tin Chat AI qua SSE (PRD 4.6, kiến trúc 8.4). Các kiểm tra chạy trước khi mở stream và trả lỗi HTTP bình thường
 * (JSON {@code ProblemDetail}): 404, 422 {@code CONVERSATION_FULL}, 503 {@code AI_DISABLED}, 503
 * {@code AI_CAPACITY_EXHAUSTED} (hết chỗ stream), 429 {@code AI_QUOTA_EXCEEDED}. Sau đó mở {@link SseEmitter} và chạy
 * stream trên executor riêng (virtual thread, giới hạn số stream cùng lúc) để request không giữ thread của Tomcat; stream
 * KHÔNG giữ kết nối DB (đọc lịch sử, lưu tin đều là transaction ngắn, ngoài lúc chờ AI; pool prod chỉ 5).
 *
 * <p>Luồng event: {@code ready} (gửi ngay) → {@code delta}… → {@code correction} (chỉ khi câu của người học có lỗi,
 * Q57) → {@code suggestions} → {@code done}, hoặc {@code error}. Khối {@code <memo>} (Q58) không gửi cho FE.
 * Chỉ lưu khi hoàn tất (tin USER và ASSISTANT trong một transaction). Mọi nhánh không lưu được đều hoàn lượt chat
 * TRƯỚC khi gửi {@code error}, để lần gửi lại ngay không bị tính hai lần. Người dùng rời trang thì lần ghi kế tiếp
 * lỗi hoặc callback của {@link SseEmitter} hủy lời gọi tới nhà cung cấp (thread bị interrupt, hoặc {@code onDelta}
 * ném lỗi để {@code ProviderChain} đóng kết nối) và hoàn lượt.
 */
@Service
public class ChatStreamService {

	private static final Logger log = LoggerFactory.getLogger(ChatStreamService.class);

	private final ConversationService conversations;

	private final ConversationRepository conversationRepository;

	private final ChatMessageRepository messages;

	private final AppUserRepository users;

	private final ObjectProvider<AiGateway> gateway;

	private final AiQuotaService quota;

	private final AiCostGuard costGuard;

	private final TransactionTemplate transactions;

	private final JsonMapper json;

	private final Clock clock;

	private final Semaphore permits;

	/** Stream không xong trong thời gian này (mặc định 60 giây, kiến trúc 8.4) thì kết thúc bằng {@code error}. */
	private final long streamTimeoutMillis;

	/**
	 * Hẹn giờ tự quản: khi {@link SseEmitter} hết timeout thì Spring đã đóng emitter nên không gửi được event
	 * {@code error} nữa; vì vậy hẹn giờ riêng đúng {@link #streamTimeoutMillis}, còn timeout của emitter đặt lớn hơn
	 * ({@link #EMITTER_TIMEOUT_MARGIN_MILLIS}) chỉ để dọn dẹp nếu hẹn giờ không chạy.
	 */
	private final ScheduledThreadPoolExecutor timer = new ScheduledThreadPoolExecutor(1, runnable -> {
		Thread thread = new Thread(runnable, "chat-stream-timer");
		thread.setDaemon(true);
		return thread;
	});

	private static final long EMITTER_TIMEOUT_MARGIN_MILLIS = 10_000;

	private final ExecutorService executor = Executors
		.newThreadPerTaskExecutor(Thread.ofVirtual().name("chat-stream-", 0).factory());

	ChatStreamService(ConversationService conversations, ConversationRepository conversationRepository,
			ChatMessageRepository messages, AppUserRepository users, ObjectProvider<AiGateway> gateway,
			AiQuotaService quota, AiCostGuard costGuard, TransactionTemplate transactions, JsonMapper json,
			Clock clock, ChatProperties properties) {
		this.conversations = conversations;
		this.conversationRepository = conversationRepository;
		this.messages = messages;
		this.users = users;
		this.gateway = gateway;
		this.quota = quota;
		this.costGuard = costGuard;
		this.transactions = transactions;
		this.json = json;
		this.clock = clock;
		this.permits = new Semaphore(properties.maxConcurrentStreams());
		this.streamTimeoutMillis = properties.streamTimeout().toMillis();
		this.timer.setRemoveOnCancelPolicy(true);
	}

	/**
	 * Kiểm tra, giữ một lượt chat rồi mở stream. Mọi {@link ApiException} ném ra ở đây xảy ra TRƯỚC khi mở stream.
	 *
	 * @throws ApiException {@code 404}, {@code 422 CONVERSATION_FULL}, {@code 503 AI_DISABLED},
	 * {@code 503 AI_CAPACITY_EXHAUSTED}, {@code 429 AI_QUOTA_EXCEEDED}
	 */
	public SseEmitter send(UUID userId, UUID conversationId, String content) {
		String message = content.strip();
		Instant receivedAt = clock.instant();
		Conversation conversation = conversations.requireOwned(userId, conversationId);
		if (!conversation.hasRoomFor(2)) {
			throw new ApiException(ErrorCode.CONVERSATION_FULL);
		}
		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		List<ChatContext.Turn> history = conversations.recentHistory(userId, conversationId)
			.stream()
			.map(m -> new ChatContext.Turn(
					m.getRole() == ChatRole.USER ? ChatContext.Role.USER : ChatContext.Role.ASSISTANT, m.getContent()))
			.toList();
		ConversationService.Memory memory = conversations.memory(userId, conversationId);
		costGuard.checkAvailable();
		AiGateway ai = gateway.getIfAvailable();
		if (ai == null) {
			throw new ApiException(ErrorCode.AI_DISABLED);
		}
		if (!permits.tryAcquire()) {
			log.warn("Chat: hết chỗ stream đồng thời");
			throw new ApiException(ErrorCode.AI_CAPACITY_EXHAUSTED);
		}
		try {
			AiQuotaTicket ticket = quota.acquire(userId, zone, AiQuotaKind.CHAT);
			ChatContext context = new ChatContext(conversation.getCharacterName(), conversation.getTopicEn(),
					memory.opening(), memory.memo(), history, message);
			Run run = new Run(ai, ticket, userId, conversationId, context, receivedAt);
			try {
				executor.execute(run);
			}
			catch (RejectedExecutionException ex) {
				quota.refund(ticket);
				throw new ApiException(ErrorCode.AI_CAPACITY_EXHAUSTED);
			}
			return run.emitter;
		}
		catch (RuntimeException ex) {
			permits.release();
			throw ex;
		}
	}

	@PreDestroy
	void shutdown() {
		timer.shutdownNow();
		executor.shutdownNow();
	}

	private static String messageFor(ErrorCode code) {
		return switch (code) {
			case AI_CAPACITY_EXHAUSTED -> "Tạm hết lượt, quay lại sau.";
			case AI_DISABLED -> "Tính năng trò chuyện AI đang tạm tắt.";
			case CONVERSATION_FULL -> "Hội thoại đã đủ 100 tin, hãy bắt đầu hội thoại mới.";
			case NOT_FOUND -> "Không tìm thấy hội thoại.";
			default -> "Trợ lý AI đang gặp sự cố, hãy thử lại sau.";
		};
	}

	/** Dừng stream vì người dùng rời đi, timeout hoặc lỗi ghi; không phải lỗi của nhà cung cấp. */
	private static final class CancelledException extends RuntimeException {

		private static final long serialVersionUID = 1L;

		CancelledException() {
			super("Stream bị hủy", null, false, false);
		}

	}

	/** Một lần gửi tin: chạy trên thread của executor, đồng thời là listener của {@link AiGateway#streamChat}. */
	private final class Run implements Runnable, ChatStreamListener {

		private final SseEmitter emitter = new SseEmitter(streamTimeoutMillis + EMITTER_TIMEOUT_MARGIN_MILLIS);

		private final AiGateway ai;

		private final AiQuotaTicket ticket;

		private final UUID userId;

		private final UUID conversationId;

		private final ChatContext context;

		private final Instant receivedAt;

		private final SuggestionStreamFilter filter = new SuggestionStreamFilter();

		/** Ai thắng được quyền kết thúc stream (gửi event cuối): worker, timeout hoặc việc client rời đi. */
		private final AtomicBoolean terminated = new AtomicBoolean();

		private final AtomicBoolean refunded = new AtomicBoolean();

		private volatile boolean cancelled;

		private volatile boolean streaming;

		private volatile Thread worker;

		/** Chỉ thread worker đọc và ghi. */
		private boolean saved;

		Run(AiGateway ai, AiQuotaTicket ticket, UUID userId, UUID conversationId, ChatContext context,
				Instant receivedAt) {
			this.ai = ai;
			this.ticket = ticket;
			this.userId = userId;
			this.conversationId = conversationId;
			this.context = context;
			this.receivedAt = receivedAt;
			emitter.onCompletion(this::onDisconnect);
			emitter.onError(ex -> onDisconnect());
			// Backstop: hẹn giờ tự quản ({@link #onTimeout}) chạy trước; emitter hết giờ thì chỉ dọn dẹp như khi client rời đi.
			emitter.onTimeout(this::onDisconnect);
		}

		@Override
		public void run() {
			worker = Thread.currentThread();
			ScheduledFuture<?> deadline = timer.schedule(() -> executor.execute(this::onTimeout), streamTimeoutMillis,
					TimeUnit.MILLISECONDS);
			try {
				send("ready", Map.of());
				streaming = true;
				try {
					ai.streamChat(context, this);
				}
				finally {
					streaming = false;
				}
			}
			catch (CancelledException ex) {
				// Client đã rời đi: không còn ai để báo lỗi.
				log.debug("Chat: stream bị hủy");
			}
			catch (RuntimeException ex) {
				log.warn("Chat: lỗi khi chạy stream: {}", ex.getClass().getSimpleName());
				fail(new ApiException(ErrorCode.AI_UNAVAILABLE));
			}
			finally {
				deadline.cancel(false);
				// Xóa cờ interrupt (nếu có) trước khi làm việc với DB.
				Thread.interrupted();
				if (!saved) {
					refundOnce();
				}
				permits.release();
			}
		}

		@Override
		public void onDelta(String text) {
			if (cancelled) {
				throw new CancelledException();
			}
			String visible = filter.accept(text);
			if (!visible.isEmpty()) {
				send("delta", Map.of("text", visible));
			}
		}

		@Override
		public void onComplete(ChatCompletion completion) {
			if (!terminated.compareAndSet(false, true)) {
				return;
			}
			completion.usage().ifPresent(usage -> recordCost(completion.providerModelKey(), usage));
			SuggestionStreamFilter.Result result = filter.finish();
			if (result.text().isBlank()) {
				log.warn("Chat: AI trả câu trả lời rỗng");
				failTerminal(new ApiException(ErrorCode.AI_UNAVAILABLE));
				return;
			}
			List<SuggestionResponse> suggestions = SuggestionParser.parse(json, result.blocks());
			CorrectionResponse correction = CorrectionParser.parse(json, result.corrections(), context.userMessage());
			String memo = CorrectionParser.memo(result.memos());
			try {
				save(result.text(), suggestions, correction, memo);
			}
			catch (ApiException ex) {
				failTerminal(ex);
				return;
			}
			catch (RuntimeException ex) {
				log.warn("Chat: không lưu được tin nhắn: {}", ex.getClass().getSimpleName());
				failTerminal(new ApiException(ErrorCode.AI_UNAVAILABLE));
				return;
			}
			saved = true;
			try {
				if (correction != null) {
					send("correction", Map.of("correction", correction));
				}
				send("suggestions", Map.of("suggestions", suggestions));
				Map<String, Object> done = new LinkedHashMap<>();
				done.put("remainingToday", ticket.remaining());
				send("done", done);
				emitter.complete();
			}
			catch (CancelledException ex) {
				// Đã lưu; client rời đi trước khi nhận hết event: không hoàn lượt.
				log.debug("Chat: client rời đi sau khi đã lưu");
			}
		}

		@Override
		public void onError(ApiException error) {
			if (!terminated.compareAndSet(false, true)) {
				return;
			}
			failTerminal(error);
		}

		private void fail(ApiException error) {
			if (terminated.compareAndSet(false, true)) {
				failTerminal(error);
			}
		}

		/** Hoàn lượt rồi mới báo {@code error} (người dùng bấm Gửi lại ngay không bị tính hai lần). */
		private void failTerminal(ApiException error) {
			refundOnce();
			try {
				send("error", Map.of("code", error.code().name(), "message", messageFor(error.code())));
				emitter.complete();
			}
			catch (CancelledException ex) {
				log.debug("Chat: client đã rời đi trước khi nhận lỗi");
			}
		}

		/** Client rời đi (đóng kết nối hoặc lỗi ghi): hủy lời gọi tới nhà cung cấp. */
		private void onDisconnect() {
			if (terminated.compareAndSet(false, true)) {
				cancel();
			}
		}

		private void onTimeout() {
			if (terminated.compareAndSet(false, true)) {
				cancel();
				refundOnce();
				try {
					send("error", Map.of("code", ErrorCode.AI_UNAVAILABLE.name(), "message",
							messageFor(ErrorCode.AI_UNAVAILABLE)));
					emitter.complete();
				}
				catch (CancelledException ex) {
					log.debug("Chat: hết giờ stream, client đã rời đi");
				}
			}
		}

		private void cancel() {
			cancelled = true;
			Thread thread = worker;
			if (streaming && thread != null) {
				thread.interrupt();
			}
		}

		private void send(String event, Object data) {
			try {
				emitter.send(SseEmitter.event().name(event).data(json.writeValueAsString(data)));
			}
			catch (IOException | IllegalStateException ex) {
				terminated.set(true);
				cancelled = true;
				throw new CancelledException();
			}
		}

		private void refundOnce() {
			if (refunded.compareAndSet(false, true)) {
				try {
					quota.refund(ticket);
				}
				catch (RuntimeException ex) {
					log.warn("Chat: không hoàn được lượt: {}", ex.getClass().getSimpleName());
				}
			}
		}

		private void recordCost(String providerModelKey, com.vocasmart.ai.gateway.Usage usage) {
			int slash = providerModelKey == null ? -1 : providerModelKey.indexOf('/');
			if (slash <= 0 || slash == providerModelKey.length() - 1) {
				return;
			}
			try {
				costGuard.record(providerModelKey.substring(0, slash), providerModelKey.substring(slash + 1), usage);
			}
			catch (RuntimeException ex) {
				// Lỗi ghi sổ không được làm hỏng câu trả lời đã có; không log nội dung.
				log.warn("Không ghi được chi phí AI cho {}", providerModelKey);
			}
		}

		/** Lưu tin USER và ASSISTANT theo cặp trong một transaction ngắn; khóa hội thoại để hai lần gửi không vượt 100 tin. */
		private void save(String answer, List<SuggestionResponse> suggestions, CorrectionResponse correction,
				String memo) {
			String suggestionsJson = json.writeValueAsString(suggestions);
			String correctionJson = correction == null ? null : json.writeValueAsString(correction);
			Instant answeredAt = clock.instant();
			if (!answeredAt.isAfter(receivedAt)) {
				// Hai tin cùng thời điểm sẽ không sắp xếp được: giữ USER trước ASSISTANT.
				answeredAt = receivedAt.plus(1, ChronoUnit.MICROS);
			}
			Instant assistantAt = answeredAt;
			transactions.executeWithoutResult(status -> {
				Conversation conversation = conversationRepository.findForUpdate(conversationId, userId)
					.orElseThrow(ApiException::notFound);
				if (!conversation.hasRoomFor(2)) {
					throw new ApiException(ErrorCode.CONVERSATION_FULL);
				}
				messages.saveAndFlush(ChatMessage.user(conversationId, context.userMessage(), correctionJson, receivedAt));
				messages.saveAndFlush(ChatMessage.assistant(conversationId, answer, suggestionsJson, memo, assistantAt));
				conversation.recordMessages(2, assistantAt);
				conversationRepository.saveAndFlush(conversation);
			});
		}

	}

}
