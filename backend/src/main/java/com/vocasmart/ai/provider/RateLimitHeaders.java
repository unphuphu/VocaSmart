package com.vocasmart.ai.provider;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Bỏ qua chủ động theo header hạn mức của Groq ở response thường (kiến trúc 8.6): khi
 * {@code x-ratelimit-remaining-requests} hoặc {@code x-ratelimit-remaining-tokens} về 0 thì mục đó hết dùng được tới
 * {@code x-ratelimit-reset-*} tương ứng. Gemini và Cloudflare không có các header này nên không bao giờ khớp.
 */
final class RateLimitHeaders {

	private RateLimitHeaders() {
	}

	/** Thời điểm mục hồi lại nếu header báo đã hết; rỗng nếu còn dùng được hoặc không có header. */
	static Optional<Instant> exhaustedUntil(Map<String, String> headers, Instant now) {
		Optional<Instant> requests = until(headers, "requests", now);
		Optional<Instant> tokens = until(headers, "tokens", now);
		if (requests.isPresent() && tokens.isPresent()) {
			return requests.get().isAfter(tokens.get()) ? requests : tokens;
		}
		return requests.isPresent() ? requests : tokens;
	}

	private static Optional<Instant> until(Map<String, String> headers, String what, Instant now) {
		String remaining = headers.get("x-ratelimit-remaining-" + what);
		if (remaining == null) {
			return Optional.empty();
		}
		try {
			if (Double.parseDouble(remaining.strip()) > 0) {
				return Optional.empty();
			}
		}
		catch (NumberFormatException ex) {
			return Optional.empty();
		}
		Optional<Duration> reset = RetryDelays.parse(headers.get("x-ratelimit-reset-" + what));
		return reset.map(delay -> now.plus(delay).plus(ProviderErrorClassifier.RETRY_MARGIN));
	}

}
