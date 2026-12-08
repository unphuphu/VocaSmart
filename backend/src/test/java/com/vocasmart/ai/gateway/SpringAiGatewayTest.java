package com.vocasmart.ai.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.vocasmart.ai.config.AiProperties;
import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.config.AiProperties.Chains;
import com.vocasmart.ai.config.AiProperties.Chat;
import com.vocasmart.ai.config.AiProperties.Price;
import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.ai.config.AiProperties.ProviderType;
import com.vocasmart.ai.config.AiProperties.QuotaWindow;
import com.vocasmart.ai.gateway.ChatContext.Role;
import com.vocasmart.ai.gateway.ChatContext.Turn;
import com.vocasmart.ai.provider.ProviderChain;
import com.vocasmart.ai.provider.ProviderCooldownRegistry;
import com.vocasmart.ai.provider.ProviderStreamClient;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;

/**
 * {@link SpringAiGateway} chạy qua Spring AI + OpenAI SDK thật nhưng nói chuyện với máy chủ HTTP giả của JDK trên
 * localhost (không gọi mạng ngoài): parse và validate JSON, chuyển mục khi 429/5xx/sai định dạng, đọc lỗi qua
 * {@code RateLimitException}, key rỗng, stream.
 */
class SpringAiGatewayTest {

	private static final Instant START = Instant.parse("2026-12-07T10:00:00Z");

	private static final String SECRET_KEY = "super-secret-key";

	private static final ChainEntry A = new ChainEntry("pa", "model-a", "low");

	private static final ChainEntry B = new ChainEntry("pb", "model-b", null);

	private HttpServer server;

	private ProviderChain chain;

	private ProviderStreamClient streamClient;

	private ProviderCooldownRegistry registry;

	private final Map<String, Handler> handlers = new ConcurrentHashMap<>();

	private final List<String> bodies = new CopyOnWriteArrayList<>();

	private final List<String> auths = new CopyOnWriteArrayList<>();

	private final List<String> usageKeys = new CopyOnWriteArrayList<>();

	private final List<Usage> usages = new CopyOnWriteArrayList<>();

	private MutableTestClock clock;

	@FunctionalInterface
	interface Handler {

		void handle(HttpExchange exchange) throws IOException;

	}

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
		for (String prefix : List.of("pa", "pb")) {
			server.createContext("/" + prefix + "/v1/chat/completions", exchange -> {
				bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
				auths.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
				handlers.get(prefix).handle(exchange);
			});
		}
		server.start();
		clock = new MutableTestClock(START);
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
		if (chain != null) {
			chain.close();
		}
		if (streamClient != null) {
			streamClient.close();
		}
	}

	private SpringAiGateway gateway(List<ChainEntry> entries) {
		return gateway(entries, SECRET_KEY, SECRET_KEY);
	}

	private SpringAiGateway gateway(List<ChainEntry> entries, String keyA, String keyB) {
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		AiProperties properties = new AiProperties(
				Map.of("pa", new Provider(ProviderType.OPENAI_COMPATIBLE, base + "/pa/v1", keyA,
						QuotaWindow.ROLLING_24H, null, false),
						"pb", new Provider(ProviderType.OPENAI_COMPATIBLE, base + "/pb/v1", keyB, QuotaWindow.DAILY,
								"America/Los_Angeles", false)),
				new Chains(entries, entries, entries),
				Map.of(A.key(), new Price(0, 0), B.key(), new Price(0, 0)), 0.66, Duration.ofSeconds(5),
				Duration.ofSeconds(15), new Chat(6, 600));
		registry = new ProviderCooldownRegistry(clock);
		chain = new ProviderChain(properties, registry);
		streamClient = ProviderStreamClient.create();
		return new SpringAiGateway(properties, chain, streamClient, (key, usage) -> {
			usageKeys.add(key);
			usages.add(usage);
		});
	}

	private static String completion(String content) {
		return "{\"id\":\"c1\",\"object\":\"chat.completion\",\"created\":1,\"model\":\"m\",\"choices\":[{\"index\":0,"
				+ "\"message\":{\"role\":\"assistant\",\"content\":" + json(content) + "},\"finish_reason\":\"stop\"}],"
				+ "\"usage\":{\"prompt_tokens\":40,\"completion_tokens\":10,\"total_tokens\":70}}";
	}

	private static String json(String text) {
		return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
	}

	private static void reply(HttpExchange exchange, int status, String body, String... headers) throws IOException {
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		for (int i = 0; i < headers.length; i += 2) {
			exchange.getResponseHeaders().add(headers[i], headers[i + 1]);
		}
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(status, bytes.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(bytes);
		}
	}

	private static final String TRANSLATION_JSON = "{\"translation\":\"Anh ấy bỏ cuộc.\",\"highlights\":["
			+ "{\"term\":\"give up\",\"meaning\":\"bỏ cuộc\",\"partOfSpeech\":\"Phrasal verb\"},"
			+ "{\"term\":\"he\",\"meaning\":\"anh ấy\",\"partOfSpeech\":\"pronoun\"},"
			+ "{\"term\":\"\",\"meaning\":\"bị bỏ vì thiếu term\"},"
			+ "{\"term\":\"quit\",\"meaning\":\"thôi\"}]}";

	// ---------------------------------------------------------------- dịch

	@Test
	void dichThanhCongQuaSpringAiVaGhiUsage() {
		handlers.put("pa", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		SpringAiGateway gateway = gateway(List.of(A, B));

		TranslationResult result = gateway.translate("He gave up.", Direction.EN_TO_VI);

		assertThat(result.translation()).isEqualTo("Anh ấy bỏ cuộc.");
		// partOfSpeech lạ ("pronoun") ⇒ bỏ trường; "Phrasal verb" chuẩn hóa; mục thiếu term bị bỏ.
		assertThat(result.highlights()).containsExactly(new TranslationResult.Highlight("give up", "bỏ cuộc", "phrasal_verb"),
				new TranslationResult.Highlight("he", "anh ấy", null),
				new TranslationResult.Highlight("quit", "thôi", null));
		assertThat(usageKeys).containsExactly("pa/model-a");
		// Usage cũng nằm trong kết quả; listener chỉ được gọi MỘT lần cho một lần dịch.
		assertThat(result.usage()).contains(new Usage(40, 30));
		assertThat(result.providerModelKey()).isEqualTo("pa/model-a");
		assertThat(usages).hasSize(1);
		// Gemini kiểu: output = total - prompt = 30 (lớn hơn completion 10).
		assertThat(usages).containsExactly(new Usage(40, 30));
		assertThat(auths).containsExactly("Bearer " + SECRET_KEY);
		String body = bodies.get(0);
		assertThat(body).contains("\"model\":\"model-a\"").contains("\"reasoning_effort\":\"low\"").contains("He gave up.");
		assertThat(body).contains("English").contains("Vietnamese").doesNotContain("include_obfuscation");
	}

	@Test
	void dichChieuViToEnDoiNgonNguTrongPrompt() {
		handlers.put("pa", exchange -> reply(exchange, 200,
				completion("{\"translation\":\"He gave up.\",\"highlights\":[]}")));
		TranslationResult result = gateway(List.of(A)).translate("Anh ấy bỏ cuộc.", Direction.VI_TO_EN);
		assertThat(result.translation()).isEqualTo("He gave up.");
		assertThat(result.highlights()).isEmpty();
		assertThat(bodies.get(0)).contains("from Vietnamese to English");
	}

	@Test
	void jsonTrongCodeFenceVanDocDuoc() {
		handlers.put("pa", exchange -> reply(exchange, 200,
				completion("```json\n{\"translation\":\"Xin chào\",\"highlights\":null}\n```")));
		assertThat(gateway(List.of(A)).translate("Hello", Direction.EN_TO_VI).translation()).isEqualTo("Xin chào");
	}

	@Test
	void groq429DocQuaRateLimitExceptionRoiChuyenMuc() {
		handlers.put("pa", exchange -> reply(exchange, 429,
				"{\"error\":{\"message\":\"Rate limit reached ... on requests per minute (RPM): Limit 30. Please try again in 2s.\","
						+ "\"type\":\"requests\",\"code\":\"rate_limit_exceeded\"}}",
				"retry-after", "2"));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		SpringAiGateway gateway = gateway(List.of(A, B));

		TranslationResult result = gateway.translate("He gave up.", Direction.EN_TO_VI);

		assertThat(result.translation()).isEqualTo("Anh ấy bỏ cuộc.");
		assertThat(usageKeys).containsExactly("pb/model-b");
		assertThat(registry.status("pa/model-a").orElseThrow().until()).isEqualTo(START.plusSeconds(3));
		// Request sau bỏ qua mục A (không gọi tới server).
		int callsToA = (int) bodies.stream().filter(b -> b.contains("model-a")).count();
		gateway.translate("again", Direction.EN_TO_VI);
		assertThat(bodies.stream().filter(b -> b.contains("model-a")).count()).isEqualTo(callsToA);
	}

	@Test
	void gemini429ThanDangMangQuaSdkKhongLamHongViecChuyenMuc() {
		// Gemini trả thân dạng MẢNG.
		handlers.put("pa", exchange -> reply(exchange, 429,
				"[{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\",\"message\":\"Quota exceeded ... Please retry in 38s.\","
						+ "\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":\"38s\"}]}}]"));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		SpringAiGateway gateway = gateway(List.of(A, B));

		gateway.translate("x", Direction.EN_TO_VI);

		var cooldown = registry.status("pa/model-a").orElseThrow();
		assertThat(cooldown.reason()).isEqualTo(ProviderCooldownRegistry.Reason.QUOTA);
		// SDK giữ nguyên thân mảng: đọc được RetryInfo.retryDelay 38s (+1 giây).
		assertThat(cooldown.until()).isEqualTo(START.plusSeconds(39));
	}

	@Test
	void groq429HanMucNgayQuaSdkBoQuaTheoRetryAfterHoacMotGio() {
		String tpd = "{\"error\":{\"message\":\"Rate limit reached ... on tokens per day (TPD): Limit 200000. Please try again in 7m26.4s.\","
				+ "\"type\":\"tokens\",\"code\":\"rate_limit_exceeded\"}}";
		handlers.put("pa", exchange -> reply(exchange, 429, tpd, "retry-after", "446"));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		SpringAiGateway gateway = gateway(List.of(A, B));
		gateway.translate("x", Direction.EN_TO_VI);
		assertThat(registry.status("pa/model-a").orElseThrow().until()).isEqualTo(START.plusSeconds(446));
	}

	@Test
	void groq429HanMucNgayKhongCoRetryAfterQuaSdkThuLaiSauMotGio() {
		String tpd = "{\"error\":{\"message\":\"... on requests per day (RPD): Limit 1000.\",\"type\":\"requests\"}}";
		handlers.put("pa", exchange -> reply(exchange, 429, tpd));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		gateway(List.of(A, B)).translate("x", Direction.EN_TO_VI);
		assertThat(registry.status("pa/model-a").orElseThrow().until()).isEqualTo(START.plus(Duration.ofHours(1)));
	}

	@Test
	void loi5xxChuyenMucVaBoQua60Giay() {
		handlers.put("pa", exchange -> reply(exchange, 503,
				"{\"error\":{\"message\":\"high demand\",\"code\":503}}"));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		gateway(List.of(A, B)).translate("x", Direction.EN_TO_VI);
		assertThat(registry.status("pa/model-a").orElseThrow().until()).isEqualTo(START.plusSeconds(60));
		assertThat(registry.status("pa/model-a").orElseThrow().reason())
			.isEqualTo(ProviderCooldownRegistry.Reason.ERROR);
	}

	@Test
	void jsonHongChuyenMucNhungKhongBoQuaMuc() {
		handlers.put("pa", exchange -> reply(exchange, 200, completion("đây không phải JSON")));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		TranslationResult result = gateway(List.of(A, B)).translate("x", Direction.EN_TO_VI);
		assertThat(result.translation()).isEqualTo("Anh ấy bỏ cuộc.");
		assertThat(usageKeys).containsExactly("pb/model-b");
		assertThat(registry.isBlocked("pa/model-a")).isFalse();
	}

	@Test
	void thieuTruongBatBuocHoacRongLaSaiDinhDang() {
		handlers.put("pa", exchange -> reply(exchange, 200, completion("{\"highlights\":[]}")));
		handlers.put("pb", exchange -> reply(exchange, 200, completion("{\"translation\":\"  \",\"highlights\":[]}")));
		SpringAiGateway gateway = gateway(List.of(A, B));
		assertThatThrownBy(() -> gateway.translate("x", Direction.EN_TO_VI)).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.AI_UNAVAILABLE));
		assertThat(usages).isEmpty();
	}

	@Test
	void noiDungRongTuNhaCungCapLaSaiDinhDang() {
		handlers.put("pa", exchange -> reply(exchange, 200,
				"{\"id\":\"c\",\"object\":\"chat.completion\",\"created\":1,\"model\":\"m\",\"choices\":[{\"index\":0,"
						+ "\"message\":{\"role\":\"assistant\",\"content\":\"\"},\"finish_reason\":\"length\"}]}"));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		assertThat(gateway(List.of(A, B)).translate("x", Direction.EN_TO_VI).translation()).isEqualTo("Anh ấy bỏ cuộc.");
	}

	@Test
	void moiMucHetHanMucThiCapacityExhaustedVaHoanLuotNamONguoiGoi() {
		handlers.put("pa", exchange -> reply(exchange, 429, "{\"error\":{\"message\":\"requests per minute (RPM)\"}}",
				"retry-after", "10"));
		handlers.put("pb", exchange -> reply(exchange, 429, "[{\"error\":{\"code\":429,\"message\":\"per day\"}}]"));
		SpringAiGateway gateway = gateway(List.of(A, B));
		assertThatThrownBy(() -> gateway.translate("x", Direction.EN_TO_VI)).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.AI_CAPACITY_EXHAUSTED));
	}

	@Test
	void keyRongKhongGoiMangVaKhongDungKeyThayThe() {
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		SpringAiGateway gateway = gateway(List.of(A, B), "", SECRET_KEY);
		gateway.translate("x", Direction.EN_TO_VI);
		assertThat(bodies).hasSize(1);
		assertThat(bodies.get(0)).contains("model-b");
		assertThat(auths).containsExactly("Bearer " + SECRET_KEY);
		assertThat(registry.status("pa/model-a").orElseThrow().permanent()).isTrue();
	}

	@Test
	void loi401TuServerBiLoaiVinhVien() {
		AtomicInteger calls = new AtomicInteger();
		handlers.put("pa", exchange -> {
			calls.incrementAndGet();
			reply(exchange, 401, "{\"error\":{\"message\":\"Invalid API Key\"}}");
		});
		handlers.put("pb", exchange -> reply(exchange, 200, completion(TRANSLATION_JSON)));
		SpringAiGateway gateway = gateway(List.of(A, B));
		gateway.translate("x", Direction.EN_TO_VI);
		gateway.translate("y", Direction.EN_TO_VI);
		assertThat(calls.get()).isEqualTo(1);
		assertThat(registry.status("pa/model-a").orElseThrow().permanent()).isTrue();
	}

	// ---------------------------------------------------------------- mở đầu hội thoại

	private static final String OPENING_JSON = "{\"characterName\":\"Emma\",\"topicEn\":\"Travel\",\"topicVi\":\"Du lịch\","
			+ "\"greeting\":\"Hi! I'm Emma. Where do you want to go?\",\"suggestions\":["
			+ "{\"en\":\"To Japan.\",\"vi\":\"Tới Nhật.\"},{\"en\":\"To Paris.\",\"vi\":\"Tới Paris.\"},"
			+ "{\"en\":\"To Da Nang.\",\"vi\":\"Tới Đà Nẵng.\"}]}";

	@Test
	void moDauHoiThoaiTraDuNhanVatVaBaGoiY() {
		handlers.put("pa", exchange -> reply(exchange, 200, completion(OPENING_JSON)));
		ConversationOpening opening = gateway(List.of(A)).openConversation("du lịch");
		assertThat(opening.characterName()).isEqualTo("Emma");
		assertThat(opening.topicVi()).isEqualTo("Du lịch");
		assertThat(opening.suggestions()).hasSize(3);
		assertThat(bodies.get(0)).contains("du lịch");
	}

	@Test
	void moDauKhongDuBaGoiYLaSaiDinhDangRoiChuyenMuc() {
		String two = OPENING_JSON.replace(",{\"en\":\"To Da Nang.\",\"vi\":\"Tới Đà Nẵng.\"}", "");
		handlers.put("pa", exchange -> reply(exchange, 200, completion(two)));
		handlers.put("pb", exchange -> reply(exchange, 200, completion(OPENING_JSON)));
		ConversationOpening opening = gateway(List.of(A, B)).openConversation("travel");
		assertThat(opening.suggestions()).hasSize(3);
		assertThat(usageKeys).containsExactly("pb/model-b");
	}

	@Test
	void moDauDuGoiYThiLayBaGoiYDau() {
		String four = OPENING_JSON.replace("]}", ",{\"en\":\"To Hue.\",\"vi\":\"Tới Huế.\"}]}");
		handlers.put("pa", exchange -> reply(exchange, 200, completion(four)));
		assertThat(gateway(List.of(A)).openConversation("travel").suggestions()).extracting(Suggestion::en)
			.containsExactly("To Japan.", "To Paris.", "To Da Nang.");
	}

	// ---------------------------------------------------------------- stream chat

	private static final class Recorder implements ChatStreamListener {

		final List<String> deltas = new ArrayList<>();

		final List<ChatCompletion> completions = new ArrayList<>();

		final List<ApiException> errors = new ArrayList<>();

		@Override
		public void onDelta(String text) {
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

	private static void sse(HttpExchange exchange, String... events) throws IOException {
		exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
		exchange.sendResponseHeaders(200, 0);
		try (OutputStream out = exchange.getResponseBody()) {
			for (String event : events) {
				out.write(("data: " + event + "\n\n").getBytes(StandardCharsets.UTF_8));
				out.flush();
			}
		}
	}

	@Test
	void streamChatGuiDungNguCanhVaTraUsageCungKhoaModel() {
		handlers.put("pa", exchange -> reply(exchange, 429, "{\"error\":{\"message\":\"requests per minute (RPM)\"}}",
				"retry-after", "2"));
		handlers.put("pb", exchange -> sse(exchange,
				"{\"choices\":[{\"delta\":{\"content\":\"Nice \"}}]}",
				"{\"choices\":[{\"delta\":{\"content\":\"one!\"},\"finish_reason\":\"stop\"}]}",
				"{\"choices\":[],\"usage\":{\"prompt_tokens\":50,\"completion_tokens\":6,\"total_tokens\":56}}",
				"[DONE]"));
		SpringAiGateway gateway = gateway(List.of(A, B));
		Recorder recorder = new Recorder();

		gateway.streamChat(new ChatContext("Emma", "Travel",
				List.of(new Turn(Role.USER, "Hi"), new Turn(Role.ASSISTANT, "Hello!")), "I like trains."), recorder);

		assertThat(recorder.deltas).containsExactly("Nice ", "one!");
		assertThat(recorder.errors).isEmpty();
		assertThat(recorder.completions).singleElement().satisfies(c -> {
			assertThat(c.fullText()).isEqualTo("Nice one!");
			assertThat(c.providerModelKey()).isEqualTo("pb/model-b");
			assertThat(c.usage()).isEqualTo(Optional.of(new Usage(50, 6)));
		});
		String streamBody = bodies.get(bodies.size() - 1);
		assertThat(streamBody).contains("\"model\":\"model-b\"")
			.contains("\"max_tokens\":600")
			.contains("\"stream\":true")
			.contains("You are Emma")
			.contains("Travel")
			.contains("{\"role\":\"user\",\"content\":\"Hi\"}")
			.contains("{\"role\":\"assistant\",\"content\":\"Hello!\"}")
			.contains("I like trains.");
		assertThat(streamBody.indexOf("Hello!")).isLessThan(streamBody.indexOf("I like trains."));
		assertThat(streamBody).doesNotContain("You opened this conversation", "Previous memo");
		assertThat(registry.isBlocked("pa/model-a")).isTrue();
	}

	@Test
	void streamChatDuaLoiChaoDauVaMemoVaoSystemPrompt() {
		handlers.put("pa", exchange -> sse(exchange,
				"{\"choices\":[{\"delta\":{\"content\":\"Ok\"},\"finish_reason\":\"stop\"}]}", "[DONE]"));
		Recorder recorder = new Recorder();

		gateway(List.of(A)).streamChat(new ChatContext("Emma", "Travel", "Hi! I'm Emma.\nWhere to?",
				"Learner likes trains. Asked about destination.", List.of(), "Paris"), recorder);

		assertThat(recorder.errors).isEmpty();
		String streamBody = bodies.get(bodies.size() - 1);
		assertThat(streamBody).contains("You opened this conversation by saying: \\\"Hi! I'm Emma. Where to?\\\"")
			.contains("Previous memo of the conversation (older messages are not shown to you): "
					+ "Learner likes trains. Asked about destination.")
			.contains("Never greet the learner again");
	}

	@Test
	void streamChatHetChuoiViHanMucBaoCapacityExhaustedQuaOnError() {
		handlers.put("pa", exchange -> reply(exchange, 429, "{\"error\":{\"message\":\"requests per minute (RPM)\"}}",
				"retry-after", "2"));
		handlers.put("pb", exchange -> reply(exchange, 429, "{\"error\":{\"message\":\"tokens per day (TPD)\"}}"));
		Recorder recorder = new Recorder();
		gateway(List.of(A, B)).streamChat(new ChatContext("Emma", "Travel", List.of(), "hi"), recorder);
		assertThat(recorder.deltas).isEmpty();
		assertThat(recorder.errors).singleElement()
			.satisfies(e -> assertThat(e.code()).isEqualTo(ErrorCode.AI_CAPACITY_EXHAUSTED));
	}

	@Test
	void streamChatKhongGuiThongTinNguoiDungChiBoiCanhHoiThoai() {
		handlers.put("pa", exchange -> sse(exchange, "{\"choices\":[{\"delta\":{\"content\":\"ok\"},\"finish_reason\":\"stop\"}]}",
				"[DONE]"));
		gateway(List.of(A)).streamChat(new ChatContext("Emma", "Travel", List.of(), "hi"), new Recorder());
		assertThat(bodies.get(0)).doesNotContain("username").doesNotContain("displayName").doesNotContain("userId");
	}

	/** Đồng hồ tối thiểu cho test (không phụ thuộc lớp test của package khác). */
	private static final class MutableTestClock extends Clock {

		private final Instant now;

		MutableTestClock(Instant now) {
			this.now = now;
		}

		@Override
		public java.time.ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(java.time.ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}

	}

}
