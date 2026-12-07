package com.vocasmart.ai.provider;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Locale;
import java.util.Optional;

import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.ai.config.AiProperties.QuotaWindow;
import com.vocasmart.ai.provider.ProviderCooldownRegistry.Reason;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Phân loại lỗi của nhà cung cấp theo bảng "Khi nào chuyển sang mục kế tiếp" (kiến trúc 8.6) và tính thời điểm hồi
 * phục. Hàm thuần: thời gian truyền qua tham số. Đọc được thân lỗi dạng đối tượng (Groq), dạng MẢNG (Gemini) và dạng
 * {@code errors[]} (Cloudflare).
 */
public final class ProviderErrorClassifier {

	/** Bỏ qua khi {@code 429} hết hạn mức phút mà không đọc được thời gian chờ. */
	static final Duration DEFAULT_MINUTE_COOLDOWN = Duration.ofSeconds(60);

	/** Bỏ qua mục lỗi {@code 5xx}, timeout, lỗi kết nối. */
	static final Duration TRANSIENT_COOLDOWN = Duration.ofSeconds(60);

	/** Cộng thêm sau thời gian chờ nhà cung cấp báo, cho chắc. */
	static final Duration RETRY_MARGIN = Duration.ofSeconds(1);

	/** Hạn mức ngày kiểu cửa sổ trượt mà không có {@code retry-after}: thử lại mỗi giờ. */
	static final Duration ROLLING_FALLBACK = Duration.ofHours(1);

	private static final JsonMapper JSON = JsonMapper.builder().build();

	/** Loại kết quả phân loại. */
	public enum Kind {

		/** {@code 429} hết hạn mức phút (hoặc không rõ loại): bỏ qua theo thời gian chờ. */
		QUOTA_MINUTE,
		/** {@code 429} hết hạn mức ngày: bỏ qua tới lúc hồi phục. */
		QUOTA_DAY,
		/** {@code 5xx}, timeout, lỗi kết nối: chuyển mục, bỏ qua 60 giây. */
		TRANSIENT,
		/** Output sai định dạng: chuyển mục, không bỏ qua. */
		BAD_OUTPUT,
		/** {@code 4xx} khác (400, 404, 422...): chuyển mục, không bỏ qua (có thể chỉ do request này). */
		REJECTED,
		/** {@code 401}/{@code 403}: không thử lại tới khi khởi động lại, log ERROR. */
		AUTH

	}

	/**
	 * Kết quả: {@code blockUntil} null nghĩa là không bỏ qua mục này ở các request sau; {@code permanent} cho
	 * {@link Kind#AUTH}.
	 */
	public record Failure(Kind kind, Instant blockUntil, boolean permanent) {

		/** Lý do cho {@link ProviderCooldownRegistry}; null nếu không bỏ qua. */
		public Reason reason() {
			return switch (kind) {
				case QUOTA_MINUTE, QUOTA_DAY -> Reason.QUOTA;
				case TRANSIENT, AUTH -> Reason.ERROR;
				case BAD_OUTPUT, REJECTED -> null;
			};
		}

		/** Có tính là "hết hạn mức" khi quyết định mã lỗi cuối chuỗi. */
		public boolean isQuota() {
			return reason() == Reason.QUOTA;
		}

	}

	private ProviderErrorClassifier() {
	}

	public static Failure classify(ProviderException error, Provider provider, Instant now) {
		return switch (error.type()) {
			case BAD_OUTPUT -> new Failure(Kind.BAD_OUTPUT, null, false);
			case TIMEOUT, IO -> new Failure(Kind.TRANSIENT, now.plus(TRANSIENT_COOLDOWN), false);
			case HTTP -> classifyHttp(error, provider, now);
		};
	}

	private static Failure classifyHttp(ProviderException error, Provider provider, Instant now) {
		int status = error.status();
		if (status == 401 || status == 403) {
			return new Failure(Kind.AUTH, null, true);
		}
		if (status == 429) {
			return classifyRateLimit(error, provider, now);
		}
		if (status >= 500 || status == 408) {
			return new Failure(Kind.TRANSIENT, now.plus(TRANSIENT_COOLDOWN), false);
		}
		return new Failure(Kind.REJECTED, null, false);
	}

	private static Failure classifyRateLimit(ProviderException error, Provider provider, Instant now) {
		JsonNode body = parse(error.body());
		String message = message(body);
		Optional<Duration> retryAfter = RetryDelays.parse(error.headers().get("retry-after"));
		if (isDailyLimit(body, message)) {
			return new Failure(Kind.QUOTA_DAY, dailyRecovery(provider, retryAfter, now), false);
		}
		Duration wait = retryAfter.or(() -> retryDelay(body))
			.or(() -> RetryDelays.fromMessage(message))
			.map(delay -> delay.plus(RETRY_MARGIN))
			.orElse(DEFAULT_MINUTE_COOLDOWN);
		return new Failure(Kind.QUOTA_MINUTE, now.plus(wait), false);
	}

	/**
	 * Thời điểm hồi phục của hạn mức ngày: {@code daily} ⇒ 0h kế tiếp theo múi giờ reset của NHÀ CUNG CẤP;
	 * {@code rolling-24h} (hoặc không khai báo) ⇒ {@code retry-after} nếu có, không thì 1 giờ (thùng token hồi dần).
	 */
	private static Instant dailyRecovery(Provider provider, Optional<Duration> retryAfter, Instant now) {
		if (provider != null && provider.quotaWindow() == QuotaWindow.DAILY) {
			return nextReset(now, provider.quotaResetZone());
		}
		return now.plus(retryAfter.orElse(ROLLING_FALLBACK));
	}

	/** 0h kế tiếp (sau {@code now}) theo {@code zone}; múi giờ thiếu hoặc sai ⇒ UTC. */
	static Instant nextReset(Instant now, String zone) {
		ZoneId zoneId = ZoneOffset.UTC;
		if (zone != null && !zone.isBlank()) {
			try {
				zoneId = ZoneId.of(zone);
			}
			catch (java.time.DateTimeException ex) {
				zoneId = ZoneOffset.UTC;
			}
		}
		ZonedDateTime local = ZonedDateTime.ofInstant(now, zoneId);
		return local.toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant();
	}

	/**
	 * Hạn mức NGÀY: Groq ghi {@code (RPD)}/{@code (TPD)} hoặc "per day" trong message, Gemini có {@code quotaId} chứa
	 * {@code PerDay}, Cloudflare báo "daily allocation ... neurons" (mã 4006). Chưa gặp thân thật của hạn mức ngày ở
	 * spike Task 42 nên nhận diện theo tài liệu của từng nhà cung cấp; không nhận ra ⇒ coi là hạn mức phút.
	 */
	private static boolean isDailyLimit(JsonNode body, String message) {
		StringBuilder haystack = new StringBuilder(message.toLowerCase(Locale.ROOT));
		JsonNode details = error(body).path("details");
		if (details.isArray()) {
			for (JsonNode detail : details) {
				for (JsonNode violation : detail.path("violations")) {
					haystack.append(' ').append(violation.path("quotaId").asString("").toLowerCase(Locale.ROOT));
				}
			}
		}
		JsonNode cloudflare = body.path("errors").path(0);
		haystack.append(' ').append(cloudflare.path("code").asString(""));
		String text = haystack.toString();
		return text.contains("perday") || text.contains("per day") || text.contains("(rpd)") || text.contains("(tpd)")
				|| text.contains("daily") || text.contains("neurons") || text.contains("4006");
	}

	/** {@code RetryInfo.retryDelay} trong {@code error.details[]} của Gemini. */
	private static Optional<Duration> retryDelay(JsonNode body) {
		JsonNode details = error(body).path("details");
		if (details.isArray()) {
			for (JsonNode detail : details) {
				JsonNode delay = detail.path("retryDelay");
				if (delay.isString()) {
					Optional<Duration> parsed = RetryDelays.parse(delay.stringValue());
					if (parsed.isPresent()) {
						return parsed;
					}
				}
			}
		}
		return Optional.empty();
	}

	/**
	 * Phần {@code error} của thân: Groq/Cloudflare là đối tượng, Gemini là mảng có một phần tử. Qua OpenAI SDK, thân
	 * của Groq chỉ còn phần bên trong {@code error} (có {@code message} ngay ở gốc): coi chính gốc là lỗi.
	 */
	private static JsonNode error(JsonNode body) {
		JsonNode root = body.isArray() ? body.path(0) : body;
		JsonNode error = root.path("error");
		if (error.isMissingNode() && root.isObject() && root.has("message")) {
			return root;
		}
		return error;
	}

	private static String message(JsonNode body) {
		JsonNode error = error(body);
		if (error.isObject()) {
			return error.path("message").asString("");
		}
		if (error.isString()) {
			return error.stringValue();
		}
		return body.path("errors").path(0).path("message").asString("");
	}

	private static JsonNode parse(String body) {
		if (body == null || body.isBlank()) {
			return JSON.missingNode();
		}
		try {
			return JSON.readTree(body);
		}
		catch (RuntimeException ex) {
			return JSON.missingNode();
		}
	}

}
