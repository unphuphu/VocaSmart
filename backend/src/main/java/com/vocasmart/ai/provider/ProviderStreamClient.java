package com.vocasmart.ai.provider;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.ai.provider.ProviderChain.StreamOutcome;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Client HTTP SSE của dự án cho chat stream (kiến trúc 8.1, Q56). Không dùng {@code ChatModel.stream()} của Spring AI
 * 2.0.3 vì nó luôn gửi {@code stream_options.include_obfuscation} (Groq và Gemini trả 400) và vỡ khi Cloudflare gửi
 * {@code delta.content} là số. Dùng cho mọi nhà cung cấp tương thích OpenAI.
 *
 * <ul>
 * <li>Lỗi HTTP (429 trước khi mở stream...) ⇒ {@link ProviderException} có mã, header và thân lỗi.</li>
 * <li>{@code delta.content} được ép về chuỗi (kể cả số); {@code usage} lấy ở chunk cuối (Gemini cần
 * {@code include_usage}, nên luôn gửi).</li>
 * <li>{@code firstDeltaTimeout} tính từ lúc gửi request tới {@code delta} đầu tiên (gồm kết nối và header).</li>
 * <li>Hủy: {@code onDelta} ném exception, hoặc thread bị ngắt ⇒ đóng kết nối ngay.</li>
 * </ul>
 */
public class ProviderStreamClient implements AutoCloseable {

	private static final int ERROR_BODY_LIMIT = 8 * 1024;

	private static final JsonMapper JSON = JsonMapper.builder().build();

	/** Một tin trong request ({@code role}: system, user, assistant). */
	public record Message(String role, String content) {
	}

	/** Request stream tới một mục; {@code reasoningEffort} null ⇒ không gửi {@code reasoning_effort}. */
	public record Request(String baseUrl, String apiKey, String model, String reasoningEffort, int maxTokens,
			List<Message> messages) {

		/** Tên không in key khi log. */
		@Override
		public String toString() {
			return "Request[baseUrl=" + baseUrl + ", model=" + model + "]";
		}

	}

	private final HttpClient http;

	private final ScheduledExecutorService watchdog = Executors.newSingleThreadScheduledExecutor(runnable -> {
		Thread thread = new Thread(runnable, "ai-stream-watchdog");
		thread.setDaemon(true);
		return thread;
	});

	public ProviderStreamClient(HttpClient http) {
		this.http = http;
	}

	public static ProviderStreamClient create() {
		return new ProviderStreamClient(HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(5))
			.build());
	}

	public StreamOutcome stream(Request request, Duration firstDeltaTimeout, Consumer<String> onDelta) {
		long startNanos = System.nanoTime();
		HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(trimSlash(request.baseUrl()) + "/chat/completions"))
			.timeout(firstDeltaTimeout)
			.header("Content-Type", "application/json")
			.header("Accept", "text/event-stream")
			.header("Authorization", "Bearer " + request.apiKey())
			.POST(HttpRequest.BodyPublishers.ofString(body(request), StandardCharsets.UTF_8))
			.build();
		HttpResponse<InputStream> response;
		try {
			response = http.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
		}
		catch (HttpTimeoutException ex) {
			throw ProviderException.timeout(ex);
		}
		catch (IOException ex) {
			throw ProviderException.io(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw ProviderException.io(ex);
		}
		Map<String, String> headers = headers(response);
		InputStream in = response.body();
		if (response.statusCode() != 200) {
			throw ProviderException.http(response.statusCode(), headers, readErrorBody(in));
		}
		return read(in, headers, firstDeltaTimeout.minusNanos(System.nanoTime() - startNanos), onDelta);
	}

	private StreamOutcome read(InputStream in, Map<String, String> headers, Duration remaining,
			Consumer<String> onDelta) {
		AtomicBoolean timedOut = new AtomicBoolean();
		ScheduledFuture<?> timer = watchdog.schedule(() -> {
			timedOut.set(true);
			closeQuietly(in);
		}, Math.max(0, remaining.toNanos()), TimeUnit.NANOSECONDS);
		StringBuilder full = new StringBuilder();
		Usage usage = null;
		boolean finished = false;
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				if (Thread.currentThread().isInterrupted()) {
					throw ProviderException.io(new InterruptedException());
				}
				if (!line.startsWith("data:")) {
					continue;
				}
				String data = line.substring(5).strip();
				if (data.equals("[DONE]")) {
					finished = true;
					break;
				}
				JsonNode chunk = parseChunk(data);
				failOnErrorChunk(chunk, headers, data);
				Usage chunkUsage = usage(chunk);
				if (chunkUsage != null) {
					usage = chunkUsage;
				}
				JsonNode choice = chunk.path("choices").path(0);
				if (choice.path("finish_reason").isString()) {
					finished = true;
				}
				String text = content(choice.path("delta").path("content"));
				if (!text.isEmpty()) {
					if (full.isEmpty()) {
						timer.cancel(false);
					}
					full.append(text);
					onDelta.accept(text);
				}
			}
		}
		catch (IOException ex) {
			throw timedOut.get() ? ProviderException.timeout(ex) : ProviderException.io(ex);
		}
		finally {
			timer.cancel(false);
			closeQuietly(in);
		}
		if (timedOut.get() && full.isEmpty()) {
			throw ProviderException.timeout(null);
		}
		if (full.isEmpty()) {
			throw ProviderException.badOutput(null);
		}
		if (!finished) {
			throw ProviderException.io(new IOException("Stream kết thúc sớm"));
		}
		return new StreamOutcome(full.toString(), Optional.ofNullable(usage), headers);
	}

	/** {@code delta.content} có thể là chuỗi hoặc số (Cloudflare); null/thiếu ⇒ rỗng. */
	private static String content(JsonNode node) {
		return node.isValueNode() && !node.isNull() ? node.asString("") : "";
	}

	private static JsonNode parseChunk(String data) {
		try {
			return JSON.readTree(data);
		}
		catch (RuntimeException ex) {
			throw ProviderException.badOutput(ex);
		}
	}

	/** Chunk {@code {"error":{...}}} giữa stream: mã số trong {@code error.code} ⇒ lỗi HTTP, không thì lỗi tạm thời. */
	private static void failOnErrorChunk(JsonNode chunk, Map<String, String> headers, String data) {
		JsonNode error = chunk.path("error");
		if (error.isMissingNode() || error.isNull()) {
			return;
		}
		int code = error.path("code").asInt(0);
		if (code >= 400) {
			throw ProviderException.http(code, headers, data);
		}
		throw ProviderException.io(new IOException("Nhà cung cấp báo lỗi giữa stream"));
	}

	private static Usage usage(JsonNode chunk) {
		JsonNode usage = chunk.path("usage");
		if (!usage.isObject()) {
			usage = chunk.path("x_groq").path("usage");
		}
		if (!usage.isObject()) {
			return null;
		}
		return Usage.of(usage.path("prompt_tokens").asLong(0), usage.path("completion_tokens").asLong(0),
				usage.path("total_tokens").asLong(0), usage.path("neurons").asDouble(0));
	}

	private static String body(Request request) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("model", request.model());
		body.put("messages", request.messages());
		body.put("stream", true);
		body.put("stream_options", Map.of("include_usage", true));
		body.put("max_tokens", request.maxTokens());
		if (request.reasoningEffort() != null && !request.reasoningEffort().isBlank()) {
			body.put("reasoning_effort", request.reasoningEffort());
		}
		return JSON.writeValueAsString(body);
	}

	private static Map<String, String> headers(HttpResponse<?> response) {
		Map<String, String> headers = new LinkedHashMap<>();
		response.headers().map().forEach((name, values) -> headers.put(name.toLowerCase(), String.join(",", values)));
		return headers;
	}

	private static String readErrorBody(InputStream in) {
		try (in) {
			return new String(in.readNBytes(ERROR_BODY_LIMIT), StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			return "";
		}
	}

	private static void closeQuietly(InputStream in) {
		try {
			in.close();
		}
		catch (IOException | RuntimeException ex) {
			// Đóng để hủy kết nối: lỗi khi đóng không đổi kết quả.
		}
	}

	private static String trimSlash(String url) {
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

	@Override
	public void close() {
		watchdog.shutdownNow();
	}

}
