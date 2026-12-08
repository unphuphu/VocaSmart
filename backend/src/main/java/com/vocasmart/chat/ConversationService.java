package com.vocasmart.chat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import com.vocasmart.ai.config.AiProperties;
import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.ConversationOpening;
import com.vocasmart.ai.gateway.Suggestion;
import com.vocasmart.ai.usage.AiCostGuard;
import com.vocasmart.ai.usage.AiQuotaKind;
import com.vocasmart.ai.usage.AiQuotaService;
import com.vocasmart.ai.usage.AiQuotaTicket;
import com.vocasmart.chat.dto.ChatMessageResponse;
import com.vocasmart.chat.dto.CorrectionResponse;
import com.vocasmart.chat.dto.ConversationDetail;
import com.vocasmart.chat.dto.ConversationPage;
import com.vocasmart.chat.dto.ConversationSummary;
import com.vocasmart.chat.dto.SuggestedTopicsResponse;
import com.vocasmart.chat.dto.SuggestionResponse;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.domain.chat.HistoryWindow;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;

/**
 * Hội thoại Chat AI (PRD 4.6, kiến trúc 5.2 và 8.4): chủ đề gợi ý, mở đầu, danh sách, chi tiết, xóa. Mở đầu giữ một
 * lượt chat, gọi AI ngoài transaction (pool prod chỉ 5 kết nối) rồi lưu hội thoại và lời chào trong một transaction
 * ngắn; AI lỗi hoặc không lưu được thì hoàn lượt. Task 50 (gửi tin qua SSE) dùng lại {@link #requireOwned},
 * {@link #recentHistory} và {@link Conversation#hasRoomFor}/{@link Conversation#recordMessages}.
 */
@Service
public class ConversationService {

	private static final Logger log = LoggerFactory.getLogger(ConversationService.class);

	private static final TypeReference<List<SuggestionResponse>> SUGGESTION_LIST = new TypeReference<>() {
	};

	/** Số gợi ý tối đa mỗi tin (PRD 4.6). */
	static final int MAX_SUGGESTIONS = 3;

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));

	private final ConversationRepository conversations;

	private final ChatMessageRepository messages;

	private final AppUserRepository users;

	private final ObjectProvider<AiGateway> gateway;

	private final AiQuotaService quota;

	private final AiCostGuard costGuard;

	private final AiProperties aiProperties;

	private final ChatProperties properties;

	private final TransactionTemplate transactions;

	private final JsonMapper json;

	private final Clock clock;

	ConversationService(ConversationRepository conversations, ChatMessageRepository messages, AppUserRepository users,
			ObjectProvider<AiGateway> gateway, AiQuotaService quota, AiCostGuard costGuard, AiProperties aiProperties,
			ChatProperties properties, TransactionTemplate transactions, JsonMapper json, Clock clock) {
		this.conversations = conversations;
		this.messages = messages;
		this.users = users;
		this.gateway = gateway;
		this.quota = quota;
		this.costGuard = costGuard;
		this.aiProperties = aiProperties;
		this.properties = properties;
		this.transactions = transactions;
		this.json = json;
		this.clock = clock;
	}

	public SuggestedTopicsResponse suggestedTopics() {
		return new SuggestedTopicsResponse(properties.suggestedTopics()
			.stream()
			.map(t -> new SuggestedTopicsResponse.Topic(t.en(), t.vi()))
			.toList());
	}

	@Transactional(readOnly = true)
	public ConversationPage list(UUID userId, int page, int size) {
		Page<Conversation> result = conversations.findByUserId(userId, PageRequest.of(page, size, NEWEST_FIRST));
		return new ConversationPage(result.getContent().stream().map(ConversationSummary::of).toList(), page, size,
				result.getTotalElements(), result.getTotalPages());
	}

	@Transactional(readOnly = true)
	public ConversationDetail get(UUID userId, UUID id) {
		Conversation conversation = requireOwned(userId, id);
		List<ChatMessageResponse> items = messages.findByConversation(userId, id)
			.stream()
			.map(this::toResponse)
			.toList();
		return ConversationDetail.of(conversation, items);
	}

	/** Xóa hội thoại; tin nhắn xóa theo bằng {@code ON DELETE CASCADE}. */
	@Transactional
	public void delete(UUID userId, UUID id) {
		conversations.delete(requireOwned(userId, id));
	}

	/**
	 * Mở đầu hội thoại: tính 1 lượt chat, AI trả nhân vật, chủ đề chuẩn hóa, lời chào và 3 gợi ý.
	 *
	 * @throws ApiException {@code 503 AI_DISABLED} (vượt trần chi phí, chưa trừ lượt), {@code 429 AI_QUOTA_EXCEEDED},
	 * {@code 502 AI_UNAVAILABLE} hoặc {@code 503 AI_CAPACITY_EXHAUSTED} (đã hoàn lượt)
	 */
	public ConversationDetail open(UUID userId, String topicInput) {
		String topic = topicInput.strip();
		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		costGuard.checkAvailable();
		AiQuotaTicket ticket = quota.acquire(userId, zone, AiQuotaKind.CHAT);
		try {
			ConversationOpening opening = callGateway(topic);
			return transactions.execute(status -> save(userId, topic, opening));
		}
		catch (RuntimeException ex) {
			quota.refund(ticket);
			throw ex;
		}
	}

	/** Hội thoại của người dùng, hoặc {@code 404} nếu không có hay thuộc người khác. */
	public Conversation requireOwned(UUID userId, UUID id) {
		return conversations.findByIdAndUserId(id, userId).orElseThrow(ApiException::notFound);
	}

	/**
	 * Các tin gần nhất gửi kèm cho AI (Q52): tối đa {@code vocasmart.ai.chat.history-window} tin, cũ trước, bắt đầu
	 * bằng tin USER. Hội thoại của người khác cho danh sách rỗng; gọi {@link #requireOwned} trước để có 404.
	 */
	public List<ChatMessage> recentHistory(UUID userId, UUID conversationId) {
		int window = Math.max(1, aiProperties.chat().historyWindow());
		List<ChatMessage> latestFirst = messages.findLatest(userId, conversationId, PageRequest.of(0, window));
		List<ChatMessage> oldestFirst = new ArrayList<>(latestFirst);
		Collections.reverse(oldestFirst);
		return HistoryWindow.startingWithUser(oldestFirst, m -> m.getRole() == ChatRole.USER);
	}

	/**
	 * Bối cảnh lâu dài của hội thoại gửi cho AI ngoài cửa sổ lịch sử (Q58): lời chào đầu của AI (tin đầu tiên, nếu là
	 * ASSISTANT) và ghi nhớ hội thoại mới nhất. Cả hai có thể {@code null}.
	 */
	public Memory memory(UUID userId, UUID conversationId) {
		String opening = messages.findFirst(userId, conversationId, PageRequest.of(0, 1))
			.stream()
			.filter(m -> m.getRole() == ChatRole.ASSISTANT)
			.map(ChatMessage::getContent)
			.findFirst()
			.orElse(null);
		String memo = messages.findLatestMemo(userId, conversationId, PageRequest.of(0, 1))
			.stream()
			.findFirst()
			.orElse(null);
		return new Memory(opening, memo);
	}

	/** Xem {@link #memory}. */
	public record Memory(String opening, String memo) {
	}

	private ConversationOpening callGateway(String topic) {
		// Cổng AI chỉ có khi cấu hình có nhà cung cấp (mọi tính năng AI tắt thì không có bean).
		AiGateway ai = gateway.getIfAvailable();
		if (ai == null) {
			throw new ApiException(ErrorCode.AI_DISABLED);
		}
		ConversationOpening opening;
		try {
			opening = ai.openConversation(topic);
		}
		catch (ApiException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			// Không log nội dung hội thoại; chỉ loại lỗi.
			log.warn("Mở đầu hội thoại: cổng AI ném {}", ex.getClass().getSimpleName());
			throw new ApiException(ErrorCode.AI_UNAVAILABLE);
		}
		if (!isUsable(opening)) {
			log.warn("Mở đầu hội thoại: AI trả về dữ liệu không dùng được");
			throw new ApiException(ErrorCode.AI_UNAVAILABLE);
		}
		return opening;
	}

	private static boolean isUsable(ConversationOpening o) {
		return o != null && fits(o.characterName(), 100) && fits(o.topicEn(), 200) && fits(o.topicVi(), 200)
				&& o.greeting() != null && !o.greeting().isBlank();
	}

	private static boolean fits(String value, int max) {
		return value != null && !value.isBlank() && value.strip().length() <= max;
	}

	private ConversationDetail save(UUID userId, String topic, ConversationOpening opening) {
		Instant now = clock.instant();
		List<SuggestionResponse> suggestions = opening.suggestions()
			.stream()
			.filter(ConversationService::hasText)
			.map(s -> new SuggestionResponse(s.en().strip(), s.vi().strip()))
			.limit(MAX_SUGGESTIONS)
			.toList();
		Conversation conversation = new Conversation(userId, topic, opening.topicEn().strip(),
				opening.topicVi().strip(), opening.characterName().strip(), now);
		conversation.recordMessages(1, now);
		conversations.saveAndFlush(conversation);
		ChatMessage greeting = messages.saveAndFlush(new ChatMessage(conversation.getId(), ChatRole.ASSISTANT,
				opening.greeting().strip(), json.writeValueAsString(suggestions), now));
		return ConversationDetail.of(conversation, List.of(toResponse(greeting)));
	}

	private static boolean hasText(Suggestion s) {
		return s != null && s.en() != null && !s.en().isBlank() && s.vi() != null && !s.vi().isBlank();
	}

	private ChatMessageResponse toResponse(ChatMessage m) {
		return new ChatMessageResponse(m.getId(), m.getRole(), m.getContent(), parseSuggestions(m.getSuggestions()),
				parseCorrection(m.getCorrection()), m.getCreatedAt());
	}

	private CorrectionResponse parseCorrection(String stored) {
		if (stored == null || stored.isBlank()) {
			return null;
		}
		try {
			return json.readValue(stored, CorrectionResponse.class);
		}
		catch (JacksonException ex) {
			return null;
		}
	}

	private List<SuggestionResponse> parseSuggestions(String stored) {
		if (stored == null || stored.isBlank()) {
			return List.of();
		}
		try {
			return json.readValue(stored, SUGGESTION_LIST);
		}
		catch (JacksonException ex) {
			return List.of();
		}
	}

}
