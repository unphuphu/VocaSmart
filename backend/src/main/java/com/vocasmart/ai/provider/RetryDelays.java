package com.vocasmart.ai.provider;

import java.time.Duration;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc thời lượng nhà cung cấp trả về: số giây của {@code retry-after} ({@code 2}, {@code 2.5}), dạng của Groq
 * ({@code 1m26.4s}, {@code 1h6m14.4s}, {@code 340ms}) và {@code retryDelay} của Gemini ({@code 38s}, {@code 27.15s}).
 */
final class RetryDelays {

	private static final Pattern PLAIN_SECONDS = Pattern.compile("^\\d+(\\.\\d+)?$");

	private static final Pattern COMPOUND = Pattern
		.compile("^(?:(\\d+(?:\\.\\d+)?)h)?(?:(\\d+(?:\\.\\d+)?)m(?!s))?(?:(\\d+(?:\\.\\d+)?)s)?(?:(\\d+(?:\\.\\d+)?)ms)?$");

	private static final Pattern IN_MESSAGE = Pattern
		.compile("(?:retry|try again) in ((?:\\d+(?:\\.\\d+)?(?:ms|h|m|s))+)", Pattern.CASE_INSENSITIVE);

	private RetryDelays() {
	}

	static Optional<Duration> parse(String text) {
		if (text == null) {
			return Optional.empty();
		}
		String value = text.strip().toLowerCase();
		if (value.isEmpty()) {
			return Optional.empty();
		}
		if (PLAIN_SECONDS.matcher(value).matches()) {
			return Optional.of(millis(Double.parseDouble(value) * 1000));
		}
		Matcher m = COMPOUND.matcher(value);
		if (!m.matches()) {
			return Optional.empty();
		}
		double ms = unit(m.group(1), 3_600_000) + unit(m.group(2), 60_000) + unit(m.group(3), 1000)
				+ unit(m.group(4), 1);
		return Optional.of(millis(ms));
	}

	/** Tìm câu "Please retry in 27.15s" / "Please try again in 2s" trong thông báo lỗi. */
	static Optional<Duration> fromMessage(String message) {
		if (message == null) {
			return Optional.empty();
		}
		Matcher m = IN_MESSAGE.matcher(message);
		return m.find() ? parse(m.group(1)) : Optional.empty();
	}

	private static double unit(String group, double factor) {
		return group == null ? 0 : Double.parseDouble(group) * factor;
	}

	private static Duration millis(double ms) {
		return Duration.ofMillis(Math.round(ms));
	}

}
