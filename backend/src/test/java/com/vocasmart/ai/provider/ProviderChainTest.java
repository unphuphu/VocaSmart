package com.vocasmart.ai.provider;

import static com.vocasmart.ai.provider.ProviderTestSupport.CLOUDFLARE;
import static com.vocasmart.ai.provider.ProviderTestSupport.GEMINI_LITE;
import static com.vocasmart.ai.provider.ProviderTestSupport.GROQ_120B;
import static com.vocasmart.ai.provider.ProviderTestSupport.GROQ_20B;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import com.vocasmart.ai.config.AiProperties;
import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.gateway.ChatStreamListener;
import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.ai.provider.ProviderChain.Result;
import com.vocasmart.ai.provider.ProviderChain.StreamCancelledException;
import com.vocasmart.ai.provider.ProviderChain.StreamOutcome;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * Chuỗi nhà cung cấp (kiến trúc 8.6) với lời gọi giả và đồng hồ cố định: mỗi dòng của bảng "Khi nào chuyển sang mục
 * kế tiếp", cách tính hồi phục, mã lỗi cuối chuỗi và log. Không gọi mạng.
 */
class ProviderChainTest {

	private static final Instant START = Instant.parse("2026-12-07T10:00:00Z");

	private static final String GROQ_RPM = "{\"error\":{\"message\":\"Rate limit reached for model `openai/gpt-oss-120b` "
			+ "on requests per minute (RPM): Limit 30, Used 30, Requested 1. Please try again in 2s.\","
			+ "\"type\":\"requests\",\"code\":\"rate_limit_exceeded\"}}";

	private static final String GROQ_TPD = "{\"error\":{\"message\":\"Rate limit reached for model `openai/gpt-oss-120b` "
			+ "on tokens per day (TPD): Limit 200000, Used 199900, Requested 500. Please try again in 7m26.4s.\","
			+ "\"type\":\"tokens\",\"code\":\"rate_limit_exceeded\"}}";

	private static final String GEMINI_MINUTE = "[{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\","
			+ "\"message\":\"Quota exceeded for metric, limit: 15, model: gemini-3.5-flash-lite\","
			+ "\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.QuotaFailure\",\"violations\":[{\"quotaId\":"
			+ "\"GenerateRequestsPerMinutePerProjectPerModel-FreeTier\"}]},"
			+ "{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":\"38s\"}]}}]";

	private static final String GEMINI_DAY = "[{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\","
			+ "\"message\":\"Quota exceeded\",\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.QuotaFailure\","
			+ "\"violations\":[{\"quotaId\":\"GenerateRequestsPerDayPerProjectPerModel-FreeTier\"}]},"
			+ "{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":\"30s\"}]}}]";

	private static final String CLOUDFLARE_DAILY = "{\"errors\":[{\"code\":4006,\"message\":\"you have used up your "
			+ "daily free allocation of 10,000 neurons, please upgrade to Cloudflare's Workers Paid plan\"}],"
			+ "\"success\":false}";

	private final MutableClock clock = new MutableClock(START);

	private ProviderCooldownRegistry registry;

	private ProviderChain chain;

	private final List<String> calls = new CopyOnWriteArrayList<>();

	private ListAppender<ILoggingEvent> logs;

	@BeforeEach
	void setUp() {
		build(Duration.ofSeconds(10), Duration.ofSeconds(30));
		logs = new ListAppender<>();
		logs.start();
		((Logger) LoggerFactory.getLogger(ProviderChain.class)).addAppender(logs);
		((Logger) LoggerFactory.getLogger(ProviderChain.class)).setLevel(Level.DEBUG);
	}

	@AfterEach
	void tearDown() {
		((Logger) LoggerFactory.getLogger(ProviderChain.class)).detachAppender(logs);
		chain.close();
	}

	private void build(Duration attemptTimeout, Duration requestTimeout) {
		if (chain != null) {
			chain.close();
		}
		AiProperties properties = ProviderTestSupport.properties(attemptTimeout, requestTimeout);
		registry = new ProviderCooldownRegistry(clock);
		chain = new ProviderChain(properties, registry);
	}

	private static ProviderException http(int status, Map<String, String> headers, String body) {
		return ProviderException.http(status, headers, body);
	}

	/** Mỗi mục trả giá trị hoặc ném exception theo kịch bản; ghi lại thứ tự gọi. */
	private Result<String> run(List<ChainEntry> entries, Map<ChainEntry, Object> script) {
		return chain.call(entries, entry -> {
			calls.add(entry.key());
			Object outcome = script.getOrDefault(entry, entry.key());
			if (outcome instanceof Exception exception) {
				throw exception;
			}
			return (String) outcome;
		});
	}

	private Instant blockedUntil(ChainEntry entry) {
		return registry.status(entry.key()).orElseThrow().until();
	}

	// ---------------------------------------------------------------- thành công, thứ tự, không thử lại

	@Test
	void mucDauThanhCongThiKhongThuMucSau() {
		Result<String> result = run(List.of(GROQ_120B, GEMINI_LITE), Map.of());
		assertThat(result.entry()).isEqualTo(GROQ_120B);
		assertThat(result.value()).isEqualTo("groq/openai/gpt-oss-120b");
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b");
	}

	@Test
	void khongThuLaiCungMotMucTrongMotRequest() {
		ApiException error = catchApi(List.of(GROQ_120B, GROQ_120B, GEMINI_LITE),
				Map.of(GROQ_120B, ProviderException.badOutput(null), GEMINI_LITE, ProviderException.badOutput(null)));
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b", "gemini/gemini-3.5-flash-lite");
		assertThat(error.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
	}

	// ---------------------------------------------------------------- 429 hạn mức phút

	@Test
	void groq429PhutDocRetryAfterCongMotGiayVaChuyenMuc() {
		Result<String> result = run(List.of(GROQ_120B, GROQ_20B),
				Map.of(GROQ_120B, http(429, Map.of("retry-after", "2"), GROQ_RPM)));
		assertThat(result.entry()).isEqualTo(GROQ_20B);
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(3));
		assertThat(registry.status(GROQ_120B.key()).orElseThrow().reason())
			.isEqualTo(ProviderCooldownRegistry.Reason.QUOTA);
	}

	@Test
	void gemini429PhutDocRetryDelayTrongThanMangCongMotGiay() {
		run(List.of(GEMINI_LITE, CLOUDFLARE), Map.of(GEMINI_LITE, http(429, Map.of(), GEMINI_MINUTE)));
		assertThat(blockedUntil(GEMINI_LITE)).isEqualTo(START.plusSeconds(39));
	}

	@Test
	void groq429PhutKhongDocDuocThoiGianThiBoQua60Giay() {
		run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, http(429, Map.of(), "")));
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(60));
	}

	@Test
	void mucDangBoQuaDuocBoQuaRoiThuLaiKhiDongHoQuaMoc() {
		Map<ChainEntry, Object> script = Map.of(GROQ_120B, http(429, Map.of("retry-after", "2"), GROQ_RPM));
		run(List.of(GROQ_120B, GROQ_20B), script);
		calls.clear();

		// Còn trong thời gian chờ: không gọi lại groq 120b.
		clock.advance(Duration.ofSeconds(2));
		run(List.of(GROQ_120B, GROQ_20B), Map.of());
		assertThat(calls).containsExactly("groq/openai/gpt-oss-20b");
		calls.clear();

		// Qua mốc (retry-after 2 giây + 1 giây): thử lại mục đầu.
		clock.advance(Duration.ofSeconds(1));
		Result<String> result = run(List.of(GROQ_120B, GROQ_20B), Map.of());
		assertThat(result.entry()).isEqualTo(GROQ_120B);
		assertThat(registry.isBlocked(GROQ_120B.key())).isFalse();
	}

	// ---------------------------------------------------------------- 429 hạn mức ngày

	@Test
	void groq429NgayRollingDungRetryAfter() {
		run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, http(429, Map.of("retry-after", "446"), GROQ_TPD)));
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(446));
	}

	@Test
	void groq429NgayRollingKhongCoRetryAfterThiThuLaiSauMotGio() {
		run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, http(429, Map.of(), GROQ_TPD)));
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plus(Duration.ofHours(1)));
	}

	@Test
	void gemini429NgayBoQuaToi0hKeTiepTheoMuiGioPacific() {
		// 2026-12-07T10:00Z = 02:00 PST ngày 7; 0h PST ngày 8 = 08:00Z ngày 8 (không dùng retryDelay 30s).
		run(List.of(GEMINI_LITE, CLOUDFLARE), Map.of(GEMINI_LITE, http(429, Map.of(), GEMINI_DAY)));
		assertThat(blockedUntil(GEMINI_LITE)).isEqualTo(Instant.parse("2026-12-08T08:00:00Z"));
	}

	@Test
	void cloudflare429NgayBoQuaToi0hUtcKeTiep() {
		run(List.of(CLOUDFLARE, GROQ_120B), Map.of(CLOUDFLARE, http(429, Map.of(), CLOUDFLARE_DAILY)));
		assertThat(blockedUntil(CLOUDFLARE)).isEqualTo(Instant.parse("2026-12-08T00:00:00Z"));
	}

	@Test
	void hanMucNgayTheoMuiGioNhaCungCapKhongTheoNguoiDung() {
		// Gần nửa đêm UTC nhưng đã qua nửa đêm Pacific lâu: Cloudflare hồi sau 30 phút, Gemini hồi sau ~8 giờ.
		clock.advance(Duration.parse("PT13H30M")); // 23:30Z ngày 7 = 15:30 PST ngày 7
		run(List.of(CLOUDFLARE, GEMINI_LITE, GROQ_120B), Map.of(CLOUDFLARE, http(429, Map.of(), CLOUDFLARE_DAILY),
				GEMINI_LITE, http(429, Map.of(), GEMINI_DAY)));
		assertThat(blockedUntil(CLOUDFLARE)).isEqualTo(Instant.parse("2026-12-08T00:00:00Z"));
		assertThat(blockedUntil(GEMINI_LITE)).isEqualTo(Instant.parse("2026-12-08T08:00:00Z"));
	}

	@Test
	void hanMucNgayConBoQuaTrongNgayVaThuLaiSauMocReset() {
		run(List.of(CLOUDFLARE, GROQ_120B), Map.of(CLOUDFLARE, http(429, Map.of(), CLOUDFLARE_DAILY)));
		calls.clear();
		clock.advance(Duration.ofHours(13)); // 23:00Z, chưa reset
		run(List.of(CLOUDFLARE, GROQ_120B), Map.of());
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b");
		calls.clear();
		clock.advance(Duration.ofHours(1)); // 00:00Z ngày 8
		run(List.of(CLOUDFLARE, GROQ_120B), Map.of());
		assertThat(calls).containsExactly("cloudflare/@cf/openai/gpt-oss-120b");
	}

	// ---------------------------------------------------------------- 5xx, timeout, kết nối

	@Test
	void loi5xxChuyenMucVaBoQua60Giay() {
		Result<String> result = run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, http(500, Map.of(), "")));
		assertThat(result.entry()).isEqualTo(GROQ_20B);
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(60));
		assertThat(registry.status(GROQ_120B.key()).orElseThrow().reason())
			.isEqualTo(ProviderCooldownRegistry.Reason.ERROR);
	}

	@Test
	void gemini503HighDemandChuyenMucVaBoQua60Giay() {
		String body = "[{\"error\":{\"code\":503,\"message\":\"This model is currently experiencing high demand.\","
				+ "\"status\":\"UNAVAILABLE\"}}]";
		run(List.of(GEMINI_LITE, GROQ_120B), Map.of(GEMINI_LITE, http(503, Map.of(), body)));
		assertThat(calls).containsExactly("gemini/gemini-3.5-flash-lite", "groq/openai/gpt-oss-120b");
		assertThat(blockedUntil(GEMINI_LITE)).isEqualTo(START.plusSeconds(60));
	}

	@Test
	void loiKetNoiChuyenMucVaBoQua60Giay() {
		run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, ProviderException.io(new IOException("reset"))));
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(60));
	}

	@Test
	void ngoaiLeLaNhuLoiTamThoi() {
		run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, new IllegalStateException("boom")));
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b", "groq/openai/gpt-oss-20b");
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(60));
	}

	@Test
	void quaAttemptTimeoutChuyenMucVaBoQua60Giay() {
		build(Duration.ofMillis(150), Duration.ofSeconds(30));
		Result<String> result = chain.call(List.of(GROQ_120B, GROQ_20B), entry -> {
			calls.add(entry.key());
			if (entry.equals(GROQ_120B)) {
				Thread.sleep(5_000);
			}
			return "ok";
		});
		assertThat(result.entry()).isEqualTo(GROQ_20B);
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(60));
	}

	@Test
	void quaRequestTimeoutDungThuCacMucConLaVaBaoUnavailable() {
		build(Duration.ofMillis(200), Duration.ofMillis(300));
		ApiException error = catchThrown(() -> chain.call(List.of(GROQ_120B, GROQ_20B, GEMINI_LITE, CLOUDFLARE), entry -> {
			calls.add(entry.key());
			Thread.sleep(5_000);
			return "ok";
		}));
		// 200ms + 100ms còn lại của ngân sách 300ms; mục thứ ba trở đi không còn thời gian.
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b", "groq/openai/gpt-oss-20b");
		assertThat(error.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
	}

	// ---------------------------------------------------------------- sai định dạng

	@Test
	void outputSaiDinhDangChuyenMucNhungKhongBoQua() {
		Result<String> result = run(List.of(GROQ_120B, GROQ_20B),
				Map.of(GROQ_120B, ProviderException.badOutput(new IllegalArgumentException("json"))));
		assertThat(result.entry()).isEqualTo(GROQ_20B);
		assertThat(registry.isBlocked(GROQ_120B.key())).isFalse();
		calls.clear();
		// Request sau vẫn thử mục đó.
		run(List.of(GROQ_120B, GROQ_20B), Map.of());
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b");
	}

	// ---------------------------------------------------------------- 401/403

	@Test
	void loi401KhongThuLaiTiKhiKhoiDongLaiVaLogError() {
		run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, http(401, Map.of(), "invalid key")));
		assertThat(registry.status(GROQ_120B.key()).orElseThrow().permanent()).isTrue();
		calls.clear();
		clock.advance(Duration.ofDays(400));
		run(List.of(GROQ_120B, GROQ_20B), Map.of());
		assertThat(calls).containsExactly("groq/openai/gpt-oss-20b");
		assertThat(logs.list).anySatisfy(event -> {
			assertThat(event.getLevel()).isEqualTo(Level.ERROR);
			assertThat(event.getFormattedMessage()).contains("groq", "từ chối key");
		});
	}

	@Test
	void loi403CungKhongThuLai() {
		run(List.of(GEMINI_LITE, GROQ_120B), Map.of(GEMINI_LITE, http(403, Map.of(), "")));
		assertThat(registry.status(GEMINI_LITE.key()).orElseThrow().permanent()).isTrue();
	}

	@Test
	void loi4xxKhacChuyenMucKhongBoQua() {
		run(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, http(400, Map.of(), "bad request")));
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b", "groq/openai/gpt-oss-20b");
		assertThat(registry.isBlocked(GROQ_120B.key())).isFalse();
	}

	// ---------------------------------------------------------------- hết chuỗi

	@Test
	void hetChuoiViMoiMucHetHanMucThiCapacityExhausted() {
		ApiException error = catchApi(List.of(GROQ_120B, GEMINI_LITE, CLOUDFLARE),
				Map.of(GROQ_120B, http(429, Map.of("retry-after", "5"), GROQ_RPM), GEMINI_LITE,
						http(429, Map.of(), GEMINI_DAY), CLOUDFLARE, http(429, Map.of(), CLOUDFLARE_DAILY)));
		assertThat(error.code()).isEqualTo(ErrorCode.AI_CAPACITY_EXHAUSTED);
		assertThat(error.code().status().value()).isEqualTo(503);
	}

	@Test
	void hetChuoiVaMoiMucDangBoQuaViHanMucThiCapacityExhausted() {
		catchApi(List.of(GROQ_120B, GEMINI_LITE), Map.of(GROQ_120B, http(429, Map.of("retry-after", "5"), GROQ_RPM),
				GEMINI_LITE, http(429, Map.of(), GEMINI_MINUTE)));
		calls.clear();
		// Request sau: mọi mục đang chờ vì hạn mức ⇒ không gọi gì, vẫn là CAPACITY_EXHAUSTED.
		ApiException error = catchApi(List.of(GROQ_120B, GEMINI_LITE), Map.of());
		assertThat(calls).isEmpty();
		assertThat(error.code()).isEqualTo(ErrorCode.AI_CAPACITY_EXHAUSTED);
	}

	@Test
	void hetChuoiVaLoiThiUnavailable502() {
		ApiException error = catchApi(List.of(GROQ_120B, GEMINI_LITE),
				Map.of(GROQ_120B, http(500, Map.of(), ""), GEMINI_LITE, http(503, Map.of(), "")));
		assertThat(error.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
		assertThat(error.code().status().value()).isEqualTo(502);
	}

	@Test
	void hetChuoiLaHonHopQuotaVaLoiThiUnavailable() {
		ApiException error = catchApi(List.of(GROQ_120B, GEMINI_LITE),
				Map.of(GROQ_120B, http(429, Map.of("retry-after", "5"), GROQ_RPM), GEMINI_LITE,
						http(500, Map.of(), "")));
		assertThat(error.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
	}

	@Test
	void hetChuoiVaMucBiBoQuaVi5xxThiUnavailableDuMucKiaHetQuota() {
		catchApi(List.of(GROQ_120B), Map.of(GROQ_120B, http(500, Map.of(), "")));
		ApiException error = catchApi(List.of(GROQ_120B, GEMINI_LITE),
				Map.of(GEMINI_LITE, http(429, Map.of(), GEMINI_MINUTE)));
		assertThat(error.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
	}

	@Test
	void hetChuoiVi401ThiUnavailable() {
		ApiException error = catchApi(List.of(GROQ_120B), Map.of(GROQ_120B, http(401, Map.of(), "")));
		assertThat(error.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
	}

	@Test
	void chuoiRongHoacNhaCungCapChuaKhaiBaoLaUnavailable() {
		assertThat(catchApi(List.of(), Map.of()).code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
		ChainEntry ghost = new ChainEntry("ghost", "m", null);
		assertThat(catchApi(List.of(ghost), Map.of()).code()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
		assertThat(calls).isEmpty();
	}

	// ---------------------------------------------------------------- log

	@Test
	void logWarnKhiChuyenMucKhongChuaNoiDungThanLoiHayKey() {
		String secretBody = "{\"error\":{\"message\":\"echo: NOI-DUNG-NGUOI-DUNG-BI-LO\"}}";
		run(List.of(GROQ_120B, GEMINI_LITE, GROQ_20B),
				Map.of(GROQ_120B, http(429, Map.of("retry-after", "2", "authorization", ProviderTestSupport.KEY), secretBody),
						GEMINI_LITE, new IllegalStateException("NOI-DUNG-NGUOI-DUNG-BI-LO " + ProviderTestSupport.KEY)));
		assertThat(logs.list).filteredOn(e -> e.getLevel() == Level.WARN).hasSize(2);
		assertThat(logs.list).anySatisfy(event -> assertThat(event.getFormattedMessage()).contains("provider=groq",
				"model=openai/gpt-oss-120b", "QUOTA_MINUTE", "http=429"));
		assertThat(logs.list).allSatisfy(event -> {
			String text = event.getFormattedMessage() + event.getThrowableProxy();
			assertThat(text).doesNotContain("NOI-DUNG-NGUOI-DUNG-BI-LO").doesNotContain(ProviderTestSupport.KEY);
		});
	}

	// ---------------------------------------------------------------- stream

	private static final class Listener implements ChatStreamListener {

		final List<String> deltas = new ArrayList<>();

		final List<ChatCompletion> completions = new ArrayList<>();

		final List<ApiException> errors = new ArrayList<>();

		boolean failOnDelta;

		@Override
		public void onDelta(String text) {
			if (failOnDelta) {
				throw new IllegalStateException("client đã ngắt");
			}
			deltas.add(text);
		}

		@Override
		public void onComplete(ChatCompletion completion) {
			completions.add(completion);
		}

		@Override
		public void onError(ApiException error) {
			errors.add(error);
		}

	}

	private static StreamOutcome outcome(String text) {
		return new StreamOutcome(text, Optional.of(new Usage(10, 5)), Map.of());
	}

	private void stream(List<ChainEntry> entries, Map<ChainEntry, Function<java.util.function.Consumer<String>, Object>> script,
			Listener listener) {
		chain.stream(entries, (entry, timeout, onDelta) -> {
			calls.add(entry.key());
			Object result = script.get(entry).apply(onDelta);
			if (result instanceof Exception exception) {
				throw exception;
			}
			return (StreamOutcome) result;
		}, listener);
	}

	@Test
	void streamChuyenMucTruocDeltaDauTien() {
		Listener listener = new Listener();
		stream(List.of(GROQ_120B, GROQ_20B),
				Map.of(GROQ_120B, onDelta -> http(429, Map.of("retry-after", "2"), GROQ_RPM), GROQ_20B, onDelta -> {
					onDelta.accept("Hi ");
					onDelta.accept("there");
					return outcome("Hi there");
				}), listener);
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b", "groq/openai/gpt-oss-20b");
		assertThat(listener.deltas).containsExactly("Hi ", "there");
		assertThat(listener.errors).isEmpty();
		assertThat(listener.completions).hasSize(1);
		assertThat(listener.completions.get(0).providerModelKey()).isEqualTo("groq/openai/gpt-oss-20b");
		assertThat(listener.completions.get(0).usage()).contains(new Usage(10, 5));
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(3));
	}

	@Test
	void streamLoiSauDeltaDauTienKhongChuyenMucMaBaoLoi() {
		Listener listener = new Listener();
		stream(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, onDelta -> {
			onDelta.accept("Hi ");
			return ProviderException.io(new IOException("đứt"));
		}, GROQ_20B, onDelta -> outcome("không được gọi")), listener);
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b");
		assertThat(listener.deltas).containsExactly("Hi ");
		assertThat(listener.completions).isEmpty();
		assertThat(listener.errors).singleElement().satisfies(e -> assertThat(e.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE));
		// Mục lỗi giữa chừng vẫn bị bỏ qua 60 giây như lỗi tạm thời.
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusSeconds(60));
	}

	@Test
	void streamHetChuoiVihanMucBaoCapacityExhaustedQuaOnError() {
		Listener listener = new Listener();
		stream(List.of(GROQ_120B, GEMINI_LITE), Map.of(GROQ_120B, onDelta -> http(429, Map.of("retry-after", "5"), GROQ_RPM),
				GEMINI_LITE, onDelta -> http(429, Map.of(), GEMINI_MINUTE)), listener);
		assertThat(listener.deltas).isEmpty();
		assertThat(listener.errors).singleElement()
			.satisfies(e -> assertThat(e.code()).isEqualTo(ErrorCode.AI_CAPACITY_EXHAUSTED));
	}

	@Test
	void streamHetChuoiViLoiBaoUnavailable() {
		Listener listener = new Listener();
		stream(List.of(GROQ_120B), Map.of(GROQ_120B, onDelta -> http(500, Map.of(), "")), listener);
		assertThat(listener.errors).singleElement().satisfies(e -> assertThat(e.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE));
	}

	@Test
	void streamNguoiNgheNemLoiThiHuyVaKhongCoCallbackNaoNuaVaKhongBoQuaMuc() {
		Listener listener = new Listener();
		listener.failOnDelta = true;
		stream(List.of(GROQ_120B, GROQ_20B), Map.of(GROQ_120B, onDelta -> {
			onDelta.accept("Hi");
			return outcome("không tới đây");
		}, GROQ_20B, onDelta -> outcome("không được gọi")), listener);
		assertThat(calls).containsExactly("groq/openai/gpt-oss-120b");
		assertThat(listener.completions).isEmpty();
		assertThat(listener.errors).isEmpty();
		assertThat(registry.isBlocked(GROQ_120B.key())).isFalse();
	}

	@Test
	void streamAttemptNhanStreamCancelledExceptionKhiNguoiNgheNem() {
		Listener listener = new Listener();
		listener.failOnDelta = true;
		List<Throwable> seen = new ArrayList<>();
		chain.stream(List.of(GROQ_120B), (entry, timeout, onDelta) -> {
			try {
				onDelta.accept("x");
			}
			catch (StreamCancelledException ex) {
				seen.add(ex);
				throw ex;
			}
			return outcome("x");
		}, listener);
		assertThat(seen).hasSize(1);
		assertThat(seen.get(0).getCause()).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void streamTruyenFirstDeltaTimeoutBangAttemptTimeout() {
		build(Duration.ofSeconds(10), Duration.ofSeconds(30));
		List<Duration> timeouts = new ArrayList<>();
		Listener listener = new Listener();
		chain.stream(List.of(GROQ_120B), (entry, timeout, onDelta) -> {
			timeouts.add(timeout);
			return outcome("ok");
		}, listener);
		assertThat(timeouts).singleElement().satisfies(t -> assertThat(t).isBetween(Duration.ofMillis(9_900), Duration.ofSeconds(10)));
	}

	@Test
	void streamHeaderGroqHetRequestBoQuaChuDongToiLucReset() {
		Listener listener = new Listener();
		chain.stream(List.of(GROQ_120B), (entry, timeout, onDelta) -> {
			onDelta.accept("ok");
			return new StreamOutcome("ok", Optional.empty(),
					Map.of("x-ratelimit-remaining-requests", "0", "x-ratelimit-reset-requests", "1m26.4s",
							"x-ratelimit-remaining-tokens", "5000", "x-ratelimit-reset-tokens", "2s"));
		}, listener);
		assertThat(listener.completions).hasSize(1);
		// 86,4 giây + 1 giây đệm.
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusMillis(87_400));
	}

	@Test
	void streamHeaderGroqHetTokenBoQuaToiResetTokens() {
		Listener listener = new Listener();
		chain.stream(List.of(GROQ_120B), (entry, timeout, onDelta) -> {
			onDelta.accept("ok");
			return new StreamOutcome("ok", Optional.empty(), Map.of("x-ratelimit-remaining-requests", "900",
					"x-ratelimit-remaining-tokens", "0", "x-ratelimit-reset-tokens", "7.5s"));
		}, listener);
		assertThat(blockedUntil(GROQ_120B)).isEqualTo(START.plusMillis(8_500));
	}

	@Test
	void streamHeaderConLuotThiKhongBoQua() {
		Listener listener = new Listener();
		chain.stream(List.of(GROQ_120B), (entry, timeout, onDelta) -> {
			onDelta.accept("ok");
			return new StreamOutcome("ok", Optional.empty(), Map.of("x-ratelimit-remaining-requests", "900",
					"x-ratelimit-reset-requests", "1m26.4s", "x-ratelimit-remaining-tokens", "7000"));
		}, listener);
		assertThat(registry.isBlocked(GROQ_120B.key())).isFalse();
	}

	// ---------------------------------------------------------------- tiện ích

	private ApiException catchApi(List<ChainEntry> entries, Map<ChainEntry, Object> script) {
		return catchThrown(() -> run(entries, script));
	}

	private static ApiException catchThrown(Runnable action) {
		Throwable thrown = null;
		try {
			action.run();
		}
		catch (Throwable ex) {
			thrown = ex;
		}
		assertThat(thrown).isInstanceOf(ApiException.class);
		return (ApiException) thrown;
	}

}
