package com.vocasmart.ai.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.ai.config.AiProperties.QuotaWindow;
import com.vocasmart.ai.provider.ProviderErrorClassifier.Failure;
import com.vocasmart.ai.provider.ProviderErrorClassifier.Kind;

/** Phân loại lỗi và tính hồi phục là hàm thuần (kiến trúc 8.6); chi tiết thêm ngoài {@link ProviderChainTest}. */
class ProviderErrorClassifierTest {

	private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

	private static final Provider GROQ = ProviderTestSupport.provider("https://g.test", QuotaWindow.ROLLING_24H, null);

	private static final Provider GEMINI = ProviderTestSupport.provider("https://m.test", QuotaWindow.DAILY,
			"America/Los_Angeles");

	private static final Provider CLOUDFLARE = ProviderTestSupport.provider("https://c.test", QuotaWindow.DAILY, "UTC");

	private static Failure http(int status, Provider provider, Map<String, String> headers, String body) {
		return ProviderErrorClassifier.classify(ProviderException.http(status, headers, body), provider, NOW);
	}

	@ParameterizedTest
	@CsvSource({ "2,2000", "2.5,2500", "1m26.4s,86400", "1h6m14.4s,3974400", "340ms,340", "38s,38000", "27.15s,27150",
			"10m4.8s,604800", "0,0" })
	void docDuocThoiLuongCuaNhaCungCap(String text, long expectedMillis) {
		assertThat(RetryDelays.parse(text)).contains(Duration.ofMillis(expectedMillis));
	}

	@ParameterizedTest
	@CsvSource(value = { "abc", "'Wed, 21 Oct 2026 07:28:00 GMT'", "''", "1x" })
	void khongDocDuocThiRong(String text) {
		assertThat(RetryDelays.parse(text)).isEmpty();
	}

	@Test
	void docThoiGianTrongThongBao() {
		assertThat(RetryDelays.fromMessage("... Please retry in 27.15s.")).contains(Duration.ofMillis(27_150));
		assertThat(RetryDelays.fromMessage("Please try again in 1m26.4s. Need more")).contains(Duration.ofMillis(86_400));
		assertThat(RetryDelays.fromMessage("không có")).isEmpty();
		assertThat(RetryDelays.fromMessage(null)).isEmpty();
	}

	@Test
	void groq429PhutKhongCoHeaderDocThongBaoTryAgainIn() {
		String body = "{\"error\":{\"message\":\"... on tokens per minute (TPM): Limit 8000, Used 7000. Please try again in 2s.\"}}";
		Failure failure = http(429, GROQ, Map.of(), body);
		assertThat(failure.kind()).isEqualTo(Kind.QUOTA_MINUTE);
		assertThat(failure.blockUntil()).isEqualTo(NOW.plusSeconds(3));
	}

	@Test
	void groq429OTPMLaHanMucPhut() {
		String body = "{\"error\":{\"message\":\"... on output tokens per minute (OTPM): Limit 1000. Please try again in 40s.\"}}";
		Failure failure = http(429, GROQ, Map.of("retry-after", "40"), body);
		assertThat(failure.kind()).isEqualTo(Kind.QUOTA_MINUTE);
		assertThat(failure.blockUntil()).isEqualTo(NOW.plusSeconds(41));
	}

	@Test
	void thanChiConPhanBenTrongErrorNhuQuaOpenAiSdkVanNhanRaHanMucNgay() {
		String body = "{\"message\":\"... on tokens per day (TPD): Limit 200000. Please try again in 7m26.4s.\",\"type\":\"tokens\"}";
		assertThat(http(429, GROQ, Map.of(), body).kind()).isEqualTo(Kind.QUOTA_DAY);
		String minute = "{\"message\":\"... on requests per minute (RPM). Please try again in 2s.\"}";
		assertThat(http(429, GROQ, Map.of(), minute).blockUntil()).isEqualTo(NOW.plusSeconds(3));
	}

	@Test
	void groq429RpdLaHanMucNgay() {
		String body = "{\"error\":{\"message\":\"... on requests per day (RPD): Limit 1000, Used 1000.\"}}";
		Failure failure = http(429, GROQ, Map.of("retry-after", "3600"), body);
		assertThat(failure.kind()).isEqualTo(Kind.QUOTA_DAY);
		assertThat(failure.blockUntil()).isEqualTo(NOW.plusSeconds(3600));
		assertThat(failure.reason()).isEqualTo(ProviderCooldownRegistry.Reason.QUOTA);
	}

	@Test
	void gemini429CoThanDangDoiTuongCungDocDuoc() {
		String body = "{\"error\":{\"code\":429,\"message\":\"Please retry in 12.5s\",\"details\":[{\"retryDelay\":\"12s\"}]}}";
		Failure failure = http(429, GEMINI, Map.of(), body);
		assertThat(failure.kind()).isEqualTo(Kind.QUOTA_MINUTE);
		assertThat(failure.blockUntil()).isEqualTo(NOW.plusSeconds(13));
	}

	@Test
	void gemini429CoThongBaoRetryInNhungKhongCoDetails() {
		String body = "[{\"error\":{\"code\":429,\"message\":\"Quota exceeded. Please retry in 27.15s.\"}}]";
		assertThat(http(429, GEMINI, Map.of(), body).blockUntil()).isEqualTo(NOW.plusMillis(28_150));
	}

	@Test
	void cloudflare429KhongPhaiHanMucNgayLaHanMucPhut() {
		String body = "{\"errors\":[{\"code\":3040,\"message\":\"Too many requests\"}],\"success\":false}";
		Failure failure = http(429, CLOUDFLARE, Map.of(), body);
		assertThat(failure.kind()).isEqualTo(Kind.QUOTA_MINUTE);
		assertThat(failure.blockUntil()).isEqualTo(NOW.plusSeconds(60));
	}

	@Test
	void thanLoiHongHoacRongKhongLamHongPhanLoai() {
		assertThat(http(429, GROQ, Map.of(), "<html>").blockUntil()).isEqualTo(NOW.plusSeconds(60));
		assertThat(http(429, GROQ, Map.of(), null).blockUntil()).isEqualTo(NOW.plusSeconds(60));
		assertThat(http(429, null, Map.of(), "[]").kind()).isEqualTo(Kind.QUOTA_MINUTE);
	}

	@Test
	void mocResetNgayTheoMuiGioVaChuyenNgay() {
		// Đúng 0h UTC thì reset kế tiếp là 24 giờ sau, không phải ngay lúc đó.
		assertThat(ProviderErrorClassifier.nextReset(Instant.parse("2026-12-08T00:00:00Z"), "UTC"))
			.isEqualTo(Instant.parse("2026-12-09T00:00:00Z"));
		assertThat(ProviderErrorClassifier.nextReset(Instant.parse("2026-12-07T23:59:59Z"), "UTC"))
			.isEqualTo(Instant.parse("2026-12-08T00:00:00Z"));
		// Pacific mùa hè (PDT, UTC-7): 0h giờ Pacific = 07:00Z.
		assertThat(ProviderErrorClassifier.nextReset(Instant.parse("2026-07-01T12:00:00Z"), "America/Los_Angeles"))
			.isEqualTo(Instant.parse("2026-07-02T07:00:00Z"));
		// Múi giờ thiếu hoặc sai ⇒ UTC.
		assertThat(ProviderErrorClassifier.nextReset(NOW, null)).isEqualTo(Instant.parse("2026-12-08T00:00:00Z"));
		assertThat(ProviderErrorClassifier.nextReset(NOW, "Không/CóThật")).isEqualTo(Instant.parse("2026-12-08T00:00:00Z"));
	}

	@Test
	void cacLoaiLoiKhac() {
		assertThat(http(500, GROQ, Map.of(), "").kind()).isEqualTo(Kind.TRANSIENT);
		assertThat(http(502, GROQ, Map.of(), "").kind()).isEqualTo(Kind.TRANSIENT);
		assertThat(http(503, GEMINI, Map.of(), "").kind()).isEqualTo(Kind.TRANSIENT);
		assertThat(http(408, GROQ, Map.of(), "").kind()).isEqualTo(Kind.TRANSIENT);
		assertThat(http(401, GROQ, Map.of(), "").kind()).isEqualTo(Kind.AUTH);
		assertThat(http(403, GROQ, Map.of(), "").permanent()).isTrue();
		assertThat(http(400, GROQ, Map.of(), "").kind()).isEqualTo(Kind.REJECTED);
		assertThat(http(404, GROQ, Map.of(), "").blockUntil()).isNull();
		Failure timeout = ProviderErrorClassifier.classify(ProviderException.timeout(null), GROQ, NOW);
		assertThat(timeout.kind()).isEqualTo(Kind.TRANSIENT);
		assertThat(timeout.blockUntil()).isEqualTo(NOW.plusSeconds(60));
		assertThat(ProviderErrorClassifier.classify(ProviderException.io(new IOException()), GROQ, NOW).kind())
			.isEqualTo(Kind.TRANSIENT);
		Failure bad = ProviderErrorClassifier.classify(ProviderException.badOutput(null), GROQ, NOW);
		assertThat(bad.kind()).isEqualTo(Kind.BAD_OUTPUT);
		assertThat(bad.blockUntil()).isNull();
		assertThat(bad.reason()).isNull();
	}

	@Test
	void headerHetLuotCuaGroqChiKhiRemainingBang0() {
		assertThat(RateLimitHeaders.exhaustedUntil(Map.of("x-ratelimit-remaining-requests", "0",
				"x-ratelimit-reset-requests", "10m4.8s"), NOW)).contains(NOW.plusMillis(605_800));
		assertThat(RateLimitHeaders.exhaustedUntil(Map.of("x-ratelimit-remaining-requests", "1",
				"x-ratelimit-reset-requests", "10m4.8s"), NOW)).isEqualTo(Optional.empty());
		assertThat(RateLimitHeaders.exhaustedUntil(Map.of(), NOW)).isEmpty();
		// Cả hai về 0: lấy mốc muộn hơn.
		assertThat(RateLimitHeaders.exhaustedUntil(Map.of("x-ratelimit-remaining-requests", "0",
				"x-ratelimit-reset-requests", "30s", "x-ratelimit-remaining-tokens", "0", "x-ratelimit-reset-tokens",
				"2s"), NOW)).contains(NOW.plusSeconds(31));
		// Hết nhưng không đọc được thời gian reset ⇒ không đoán.
		assertThat(RateLimitHeaders.exhaustedUntil(Map.of("x-ratelimit-remaining-requests", "0"), NOW)).isEmpty();
	}

}
