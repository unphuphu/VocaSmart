package com.vocasmart.ai.provider;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vocasmart.ai.config.AiProperties;
import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.ai.gateway.ChatStreamListener;
import com.vocasmart.ai.gateway.ChatStreamListener.ChatCompletion;
import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.ai.provider.ProviderCooldownRegistry.Cooldown;
import com.vocasmart.ai.provider.ProviderCooldownRegistry.Reason;
import com.vocasmart.ai.provider.ProviderErrorClassifier.Failure;
import com.vocasmart.ai.provider.ProviderErrorClassifier.Kind;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;

/**
 * Thử lần lượt các mục của một chuỗi (kiến trúc 8.6): bỏ qua mục đang trong thời gian chờ, mỗi mục tối đa một lần
 * mỗi request, {@code attempt-timeout} cho mỗi lần thử và {@code request-timeout} cho cả chuỗi. Phân loại lỗi và cập
 * nhật {@link ProviderCooldownRegistry} theo {@link ProviderErrorClassifier}. Hết chuỗi mà mọi mục đều vì hạn mức ⇒
 * {@code AI_CAPACITY_EXHAUSTED} (503), còn lại ⇒ {@code AI_UNAVAILABLE} (502).
 *
 * <p>
 * Log WARN khi chuyển mục chỉ có id nhà cung cấp, model, loại lỗi và mã HTTP; không bao giờ có nội dung người dùng/AI,
 * thân lỗi, key hay tên đăng nhập.
 */
public class ProviderChain implements AutoCloseable {

	private static final Logger log = LoggerFactory.getLogger(ProviderChain.class);

	/** Một lần gọi không stream tới một mục; ném lỗi để chuỗi phân loại. */
	@FunctionalInterface
	public interface Attempt<T> {

		T run(ChainEntry entry) throws Exception;

	}

	/** Kết quả thành công kèm mục đã trả lời (để ghi chi phí theo {@code provider/model}). */
	public record Result<T>(ChainEntry entry, T value) {
	}

	/**
	 * Một lần stream tới một mục. {@code firstDeltaTimeout} là thời gian tối đa tới {@code delta} đầu tiên; mọi
	 * {@code delta} phải đi qua {@code onDelta}.
	 */
	@FunctionalInterface
	public interface StreamAttempt {

		StreamOutcome run(ChainEntry entry, Duration firstDeltaTimeout, Consumer<String> onDelta) throws Exception;

	}

	/** Kết thúc stream: toàn văn, usage (nếu nhà cung cấp báo) và header của response (để bỏ qua chủ động). */
	public record StreamOutcome(String fullText, Optional<Usage> usage, Map<String, String> responseHeaders) {
	}

	/** Người nghe ném lỗi từ {@code onDelta} (ví dụ người dùng đã rời trang): hủy stream, không chuyển mục. */
	public static class StreamCancelledException extends RuntimeException {

		public StreamCancelledException(Throwable cause) {
			super("Stream bị hủy", cause);
		}

	}

	private final AiProperties properties;

	private final ProviderCooldownRegistry registry;

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	public ProviderChain(AiProperties properties, ProviderCooldownRegistry registry) {
		this.properties = properties;
		this.registry = registry;
	}

	/** Gọi không stream. Ném {@link ApiException} {@code AI_CAPACITY_EXHAUSTED} hoặc {@code AI_UNAVAILABLE}. */
	public <T> Result<T> call(List<ChainEntry> chain, Attempt<T> attempt) {
		Run run = new Run(chain);
		for (ChainEntry entry : chain) {
			Duration timeout = run.prepare(entry);
			if (timeout == null) {
				if (run.deadlineExceeded) {
					break;
				}
				continue;
			}
			try {
				return new Result<>(entry, runWithTimeout(attempt, entry, timeout));
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new ApiException(ErrorCode.AI_UNAVAILABLE);
			}
			catch (Exception ex) {
				run.failed(entry, ex);
			}
		}
		throw run.exhausted();
	}

	/**
	 * Chat stream. Chỉ chuyển mục trước {@code delta} đầu tiên; lỗi sau đó ⇒ {@code listener.onError}. Chạy trên
	 * thread gọi. Nếu {@code listener.onDelta} ném exception thì stream bị hủy (đóng kết nối tới nhà cung cấp) và
	 * không còn callback nào nữa.
	 */
	public void stream(List<ChainEntry> chain, StreamAttempt attempt, ChatStreamListener listener) {
		Run run = new Run(chain);
		for (ChainEntry entry : chain) {
			Duration timeout = run.prepare(entry);
			if (timeout == null) {
				if (run.deadlineExceeded) {
					break;
				}
				continue;
			}
			AtomicBoolean deltaSent = new AtomicBoolean();
			AtomicBoolean cancelled = new AtomicBoolean();
			Consumer<String> sink = text -> {
				deltaSent.set(true);
				try {
					listener.onDelta(text);
				}
				catch (RuntimeException ex) {
					cancelled.set(true);
					throw new StreamCancelledException(ex);
				}
			};
			StreamOutcome outcome;
			try {
				outcome = attempt.run(entry, timeout, sink);
			}
			catch (Exception ex) {
				if (cancelled.get()) {
					return;
				}
				if (ex instanceof InterruptedException || Thread.currentThread().isInterrupted()) {
					Thread.currentThread().interrupt();
					listener.onError(new ApiException(ErrorCode.AI_UNAVAILABLE));
					return;
				}
				run.failed(entry, ex);
				if (deltaSent.get()) {
					listener.onError(new ApiException(ErrorCode.AI_UNAVAILABLE));
					return;
				}
				continue;
			}
			RateLimitHeaders.exhaustedUntil(outcome.responseHeaders(), registry.now())
				.ifPresent(until -> registry.block(entry.key(), until, Reason.QUOTA));
			listener.onComplete(new ChatCompletion(outcome.fullText(), outcome.usage(), entry.key()));
			return;
		}
		listener.onError(run.exhausted());
	}

	private <T> T runWithTimeout(Attempt<T> attempt, ChainEntry entry, Duration timeout) throws Exception {
		Future<T> future = executor.submit(() -> attempt.run(entry));
		try {
			return future.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
		}
		catch (TimeoutException ex) {
			future.cancel(true);
			throw ProviderException.timeout(ex);
		}
		catch (InterruptedException ex) {
			future.cancel(true);
			throw ex;
		}
		catch (ExecutionException ex) {
			Throwable cause = ex.getCause();
			if (cause instanceof Exception exception) {
				throw exception;
			}
			throw ex;
		}
	}

	@Override
	public void close() {
		executor.close();
	}

	/** Trạng thái một request đi qua chuỗi. */
	private final class Run {

		private final long deadlineNanos;

		/** Mọi mục bị loại (bỏ qua hoặc vừa lỗi) đều vì hạn mức. */
		private boolean allQuota;

		private boolean deadlineExceeded;

		/** Mục đã được thử trong request này: không thử lại cùng một mục (kiến trúc 8.6). */
		private final Set<String> tried = new HashSet<>();

		Run(List<ChainEntry> chain) {
			this.deadlineNanos = System.nanoTime() + properties.requestTimeout().toNanos();
			this.allQuota = !chain.isEmpty();
		}

		/** Thời gian tối đa cho lần thử tới {@code entry}; null nếu phải bỏ qua mục này (hoặc hết giờ). */
		Duration prepare(ChainEntry entry) {
			if (tried.contains(entry.key())) {
				return null;
			}
			Provider provider = properties.providers().get(entry.provider());
			if (provider == null) {
				allQuota = false;
				log.warn("AI bỏ qua mục {}: nhà cung cấp chưa khai báo", entry.key());
				return null;
			}
			Optional<Cooldown> blocked = registry.status(entry.key());
			if (blocked.isPresent()) {
				if (blocked.get().reason() != Reason.QUOTA) {
					allQuota = false;
				}
				log.debug("AI bỏ qua mục {}: đang chờ ({})", entry.key(), blocked.get().reason());
				return null;
			}
			long remaining = deadlineNanos - System.nanoTime();
			if (remaining > 0) {
				tried.add(entry.key());
			}
			if (remaining <= 0) {
				allQuota = false;
				deadlineExceeded = true;
				log.warn("AI hết request-timeout {}, dừng thử các mục còn lại", properties.requestTimeout());
				return null;
			}
			Duration attemptTimeout = properties.attemptTimeout();
			return Duration.ofNanos(Math.min(remaining, attemptTimeout.toNanos()));
		}

		void failed(ChainEntry entry, Exception error) {
			ProviderException normalized = normalize(error);
			Provider provider = properties.providers().get(entry.provider());
			Instant now = registry.now();
			Failure failure = ProviderErrorClassifier.classify(normalized, provider, now);
			if (!failure.isQuota()) {
				allQuota = false;
			}
			if (failure.permanent()) {
				registry.disable(entry.key());
			}
			else if (failure.blockUntil() != null) {
				registry.block(entry.key(), failure.blockUntil(), failure.reason());
			}
			if (failure.kind() == Kind.AUTH) {
				log.error("AI nhà cung cấp {} model {} từ chối key (HTTP {}), không thử lại tới khi khởi động lại",
						entry.provider(), entry.model(), normalized.status());
			}
			else {
				// Chỉ tên lớp của lỗi lạ (không phải thông điệp), để biết lỗi lập trình mà không lộ nội dung.
				log.warn("AI chuyển mục: provider={} model={} lý do={} loại={} http={} lỗi={} bỏ qua tới={}",
						entry.provider(), entry.model(), failure.kind(), normalized.type(), normalized.status(),
						error instanceof ProviderException ? "-" : error.getClass().getSimpleName(),
						failure.blockUntil() == null ? "không" : failure.blockUntil());
			}
		}

		ApiException exhausted() {
			ErrorCode code = allQuota ? ErrorCode.AI_CAPACITY_EXHAUSTED : ErrorCode.AI_UNAVAILABLE;
			log.warn("AI hết chuỗi: {}", code);
			return new ApiException(code);
		}

	}

	/** Đưa mọi exception về {@link ProviderException} (lỗi lạ coi như lỗi tạm thời). */
	private static ProviderException normalize(Throwable error) {
		Throwable t = error;
		while (t != null) {
			if (t instanceof ProviderException providerException) {
				return providerException;
			}
			t = t.getCause();
		}
		return ProviderException.io(error);
	}

}
