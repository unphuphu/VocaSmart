package com.vocasmart.ai.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.ai.provider.ProviderChain.StreamCancelledException;
import com.vocasmart.ai.provider.ProviderChain.StreamOutcome;
import com.vocasmart.ai.provider.ProviderStreamClient.Message;
import com.vocasmart.ai.provider.ProviderStreamClient.Request;

/**
 * {@link ProviderStreamClient} với máy chủ HTTP giả của JDK (không gọi mạng thật): chunk, usage, 429 trước stream,
 * {@code delta.content} là số, hủy, timeout tới delta đầu tiên.
 */
class ProviderStreamClientTest {

	private HttpServer server;

	private ProviderStreamClient client;

	private final AtomicReference<String> requestBody = new AtomicReference<>();

	private final AtomicReference<String> requestAuth = new AtomicReference<>();

	private final AtomicReference<String> requestPath = new AtomicReference<>();

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
		client = ProviderStreamClient.create();
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
		client.close();
	}

	private void handle(HttpHandler handler) {
		server.createContext("/v1/chat/completions", exchange -> {
			requestPath.set(exchange.getRequestURI().getPath());
			requestAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
			requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			handler.handle(exchange);
		});
		server.start();
	}

	private Request request(String effort) {
		return new Request("http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "k-secret", "m-1", effort, 600,
				List.of(new Message("system", "sys"), new Message("user", "xin chào")));
	}

	private static void sse(HttpExchange exchange, String... events) throws IOException {
		exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
		exchange.getResponseHeaders().add("x-ratelimit-remaining-requests", "999");
		exchange.sendResponseHeaders(200, 0);
		try (OutputStream out = exchange.getResponseBody()) {
			for (String event : events) {
				out.write(("data: " + event + "\n\n").getBytes(StandardCharsets.UTF_8));
				out.flush();
			}
		}
	}

	private static String delta(String content) {
		return "{\"choices\":[{\"index\":0,\"delta\":{\"content\":" + content + "},\"finish_reason\":null}]}";
	}

	private StreamOutcome run(Request request, List<String> deltas) {
		return client.stream(request, Duration.ofSeconds(5), deltas::add);
	}

	@Test
	void docChunkTungDeltaVaUsageOChunkCuoi() {
		handle(exchange -> sse(exchange, delta("\"Hel\""), delta("\"lo \""), delta("\"Việt\""),
				"{\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}",
				"{\"choices\":[],\"usage\":{\"prompt_tokens\":20,\"completion_tokens\":7,\"total_tokens\":27}}",
				"[DONE]"));
		List<String> deltas = new ArrayList<>();
		StreamOutcome outcome = run(request("low"), deltas);

		assertThat(deltas).containsExactly("Hel", "lo ", "Việt");
		assertThat(outcome.fullText()).isEqualTo("Hello Việt");
		assertThat(outcome.usage()).contains(new Usage(20, 7));
		assertThat(outcome.responseHeaders()).containsEntry("x-ratelimit-remaining-requests", "999");
	}

	@Test
	void guiDungRequestKhongCoIncludeObfuscationVaCoIncludeUsage() {
		handle(exchange -> sse(exchange, delta("\"ok\""), "[DONE]"));
		run(request("minimal"), new ArrayList<>());

		assertThat(requestPath.get()).isEqualTo("/v1/chat/completions");
		assertThat(requestAuth.get()).isEqualTo("Bearer k-secret");
		assertThat(requestBody.get()).contains("\"stream\":true")
			.contains("\"stream_options\":{\"include_usage\":true}")
			.contains("\"model\":\"m-1\"")
			.contains("\"max_tokens\":600")
			.contains("\"reasoning_effort\":\"minimal\"")
			.contains("\"role\":\"system\"")
			.contains("xin chào")
			.doesNotContain("include_obfuscation");
	}

	@Test
	void khongGuiReasoningEffortKhiKhongCauHinh() {
		handle(exchange -> sse(exchange, delta("\"ok\""), "[DONE]"));
		run(request(null), new ArrayList<>());
		assertThat(requestBody.get()).doesNotContain("reasoning_effort");
	}

	@Test
	void deltaContentLaSoDuocEpVeChuoi() {
		// Cloudflare đôi khi gửi "content":1 khi token là "1".
		handle(exchange -> sse(exchange, delta("\"Số \""), delta("1"), delta("2"), delta("null"), "[DONE]"));
		List<String> deltas = new ArrayList<>();
		StreamOutcome outcome = run(request("low"), deltas);
		assertThat(deltas).containsExactly("Số ", "1", "2");
		assertThat(outcome.fullText()).isEqualTo("Số 12");
	}

	@Test
	void usageCuaGeminiTinhTheoTotalTruPrompt() {
		// Gemini: completion_tokens không gồm token suy luận, total_tokens có gồm.
		handle(exchange -> sse(exchange, delta("\"ok\""),
				"{\"choices\":[],\"usage\":{\"prompt_tokens\":30,\"completion_tokens\":10,\"total_tokens\":90}}",
				"[DONE]"));
		assertThat(run(request("minimal"), new ArrayList<>()).usage()).contains(new Usage(30, 60));
	}

	@Test
	void usageCloudflareLayChunkCuoiVaNeurons() {
		handle(exchange -> sse(exchange,
				"{\"choices\":[{\"delta\":{\"content\":\"a\"}}],\"usage\":{\"prompt_tokens\":5,\"completion_tokens\":1,"
						+ "\"total_tokens\":6,\"neurons\":1.5}}",
				"{\"choices\":[{\"delta\":{\"content\":\"b\"},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":5,"
						+ "\"completion_tokens\":2,\"total_tokens\":7,\"neurons\":8.25}}",
				"[DONE]"));
		assertThat(run(request("low"), new ArrayList<>()).usage()).contains(new Usage(5, 2, 8.25));
	}

	@Test
	void khongCoUsageThiRong() {
		handle(exchange -> sse(exchange, delta("\"ok\""), "[DONE]"));
		assertThat(run(request("low"), new ArrayList<>()).usage()).isEmpty();
	}

	@Test
	void groqUsageNamTrongXGroq() {
		handle(exchange -> sse(exchange, delta("\"ok\""),
				"{\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}],\"x_groq\":{\"usage\":{\"prompt_tokens\":3,"
						+ "\"completion_tokens\":4,\"total_tokens\":7}}}",
				"[DONE]"));
		assertThat(run(request("low"), new ArrayList<>()).usage()).contains(new Usage(3, 4));
	}

	@Test
	void ketThucBangFinishReasonKhongCanDone() {
		handle(exchange -> sse(exchange, delta("\"ok\""), "{\"choices\":[{\"delta\":{},\"finish_reason\":\"length\"}]}"));
		assertThat(run(request("low"), new ArrayList<>()).fullText()).isEqualTo("ok");
	}

	// ---------------------------------------------------------------- lỗi

	@Test
	void loi429TruocKhiMoStreamCoMaHeaderVaThan() {
		handle(exchange -> {
			exchange.getResponseHeaders().add("Retry-After", "2");
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			byte[] body = "{\"error\":{\"message\":\"on requests per minute (RPM)\"}}".getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(429, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		List<String> deltas = new ArrayList<>();
		assertThatThrownBy(() -> run(request("low"), deltas)).isInstanceOfSatisfying(ProviderException.class, ex -> {
			assertThat(ex.type()).isEqualTo(ProviderException.Type.HTTP);
			assertThat(ex.status()).isEqualTo(429);
			assertThat(ex.headers()).containsEntry("retry-after", "2");
			assertThat(ex.body()).contains("(RPM)");
			// Thông báo của exception không chứa thân lỗi hay key.
			assertThat(ex.getMessage()).isEqualTo("HTTP 429").doesNotContain("k-secret");
		});
		assertThat(deltas).isEmpty();
	}

	@Test
	void loi429ThanDangMangCuaGeminiDuocGiuNguyen() {
		String body = "[{\"error\":{\"code\":429,\"details\":[{\"retryDelay\":\"38s\"}]}}]";
		handle(exchange -> {
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(429, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		assertThatThrownBy(() -> run(request("minimal"), new ArrayList<>())).isInstanceOfSatisfying(
				ProviderException.class, ex -> assertThat(ex.body()).isEqualTo(body));
	}

	@Test
	void loi503VaThanRongKhongNemLoiPhu() {
		handle(exchange -> {
			exchange.sendResponseHeaders(503, -1);
			exchange.close();
		});
		assertThatThrownBy(() -> run(request("low"), new ArrayList<>())).isInstanceOfSatisfying(ProviderException.class,
				ex -> {
					assertThat(ex.status()).isEqualTo(503);
					assertThat(ex.body()).isEmpty();
				});
	}

	@Test
	void ketNoiBiTuChoiLaLoiIo() {
		Request unreachable = new Request("http://127.0.0.1:1/v1", "k", "m", null, 100, List.of(new Message("user", "x")));
		assertThatThrownBy(() -> client.stream(unreachable, Duration.ofSeconds(2), text -> {
		})).isInstanceOfSatisfying(ProviderException.class,
				ex -> assertThat(ex.type()).isIn(ProviderException.Type.IO, ProviderException.Type.TIMEOUT));
	}

	@Test
	void chunkJsonHongLaSaiDinhDang() {
		handle(exchange -> sse(exchange, "{không phải json", "[DONE]"));
		assertThatThrownBy(() -> run(request("low"), new ArrayList<>())).isInstanceOfSatisfying(ProviderException.class,
				ex -> assertThat(ex.type()).isEqualTo(ProviderException.Type.BAD_OUTPUT));
	}

	@Test
	void streamRongKhongCoNoiDungLaSaiDinhDang() {
		handle(exchange -> sse(exchange, "{\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}", "[DONE]"));
		assertThatThrownBy(() -> run(request("low"), new ArrayList<>())).isInstanceOfSatisfying(ProviderException.class,
				ex -> assertThat(ex.type()).isEqualTo(ProviderException.Type.BAD_OUTPUT));
	}

	@Test
	void streamDutGiuaChungLaLoiIo() {
		handle(exchange -> sse(exchange, delta("\"mới nửa câu\"")));
		List<String> deltas = new ArrayList<>();
		assertThatThrownBy(() -> run(request("low"), deltas)).isInstanceOfSatisfying(ProviderException.class,
				ex -> assertThat(ex.type()).isEqualTo(ProviderException.Type.IO));
		assertThat(deltas).containsExactly("mới nửa câu");
	}

	@Test
	void chunkLoiGiuaStreamCoMaSoThanhLoiHttp() {
		handle(exchange -> sse(exchange, delta("\"a\""),
				"{\"error\":{\"code\":429,\"message\":\"quota\"}}"));
		assertThatThrownBy(() -> run(request("low"), new ArrayList<>())).isInstanceOfSatisfying(ProviderException.class,
				ex -> {
					assertThat(ex.type()).isEqualTo(ProviderException.Type.HTTP);
					assertThat(ex.status()).isEqualTo(429);
				});
	}

	// ---------------------------------------------------------------- timeout và hủy

	@Test
	void quaFirstDeltaTimeoutKhiServerKhongTraGi() {
		CountDownLatch release = new CountDownLatch(1);
		handle(exchange -> {
			try {
				release.await(10, TimeUnit.SECONDS);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			exchange.close();
		});
		long start = System.nanoTime();
		assertThatThrownBy(() -> client.stream(request("low"), Duration.ofMillis(400), text -> {
		})).isInstanceOfSatisfying(ProviderException.class,
				ex -> assertThat(ex.type()).isEqualTo(ProviderException.Type.TIMEOUT));
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(3));
		release.countDown();
	}

	@Test
	void quaFirstDeltaTimeoutKhiDaCoHeaderNhungChuaCoDelta() {
		CountDownLatch release = new CountDownLatch(1);
		handle(exchange -> {
			exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
			exchange.sendResponseHeaders(200, 0);
			exchange.getResponseBody().write(": keep-alive\n\n".getBytes(StandardCharsets.UTF_8));
			exchange.getResponseBody().flush();
			try {
				release.await(10, TimeUnit.SECONDS);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			exchange.close();
		});
		long start = System.nanoTime();
		assertThatThrownBy(() -> client.stream(request("low"), Duration.ofMillis(500), text -> {
		})).isInstanceOfSatisfying(ProviderException.class,
				ex -> assertThat(ex.type()).isEqualTo(ProviderException.Type.TIMEOUT));
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(3));
		release.countDown();
	}

	@Test
	void timeoutChiTinhToiDeltaDauTienKhongCatStreamDangChay() {
		handle(exchange -> {
			exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
			exchange.sendResponseHeaders(200, 0);
			try (OutputStream out = exchange.getResponseBody()) {
				for (int i = 0; i < 6; i++) {
					out.write(("data: " + delta("\"x\"") + "\n\n").getBytes(StandardCharsets.UTF_8));
					out.flush();
					Thread.sleep(150);
				}
				out.write("data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8));
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
		});
		// Tổng thời gian stream ~0,9 giây dài hơn timeout 500ms nhưng delta đầu tiên tới ngay.
		StreamOutcome outcome = client.stream(request("low"), Duration.ofMillis(500), text -> {
		});
		assertThat(outcome.fullText()).isEqualTo("xxxxxx");
	}

	@Test
	void huyStreamGiuaChungDongKetNoiVaServerThayNgat() throws Exception {
		CountDownLatch disconnected = new CountDownLatch(1);
		List<Integer> sent = new CopyOnWriteArrayList<>();
		handle(exchange -> {
			exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
			exchange.sendResponseHeaders(200, 0);
			try (OutputStream out = exchange.getResponseBody()) {
				for (int i = 0; i < 200; i++) {
					out.write(("data: " + delta("\"tok" + i + " \"") + "\n\n").getBytes(StandardCharsets.UTF_8));
					out.flush();
					sent.add(i);
					Thread.sleep(25);
				}
			}
			catch (IOException ex) {
				disconnected.countDown();
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
		});
		List<String> deltas = new ArrayList<>();
		assertThatThrownBy(() -> client.stream(request("low"), Duration.ofSeconds(5), text -> {
			deltas.add(text);
			if (deltas.size() == 2) {
				throw new StreamCancelledException(new IllegalStateException("người dùng rời trang"));
			}
		})).isInstanceOf(StreamCancelledException.class);

		assertThat(deltas).hasSize(2);
		assertThat(disconnected.await(3, TimeUnit.SECONDS)).as("server phát hiện client đã đóng kết nối").isTrue();
		assertThat(sent.size()).as("server dừng sớm, không gửi hết 200 chunk").isLessThan(100);
	}

	@Test
	void luongBiNgatThiDungVaDongKetNoi() throws Exception {
		CountDownLatch disconnected = new CountDownLatch(1);
		handle(exchange -> {
			exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
			exchange.sendResponseHeaders(200, 0);
			try (OutputStream out = exchange.getResponseBody()) {
				for (int i = 0; i < 200; i++) {
					out.write(("data: " + delta("\"t\"") + "\n\n").getBytes(StandardCharsets.UTF_8));
					out.flush();
					Thread.sleep(25);
				}
			}
			catch (IOException ex) {
				disconnected.countDown();
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
		});
		AtomicReference<Throwable> thrown = new AtomicReference<>();
		Thread caller = new Thread(() -> {
			try {
				client.stream(request("low"), Duration.ofSeconds(5), text -> Thread.currentThread().interrupt());
			}
			catch (Throwable ex) {
				thrown.set(ex);
			}
		});
		caller.start();
		caller.join(5_000);
		assertThat(thrown.get()).isInstanceOfSatisfying(ProviderException.class,
				ex -> assertThat(ex.type()).isEqualTo(ProviderException.Type.IO));
		assertThat(disconnected.await(3, TimeUnit.SECONDS)).isTrue();
	}

}
