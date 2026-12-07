package com.vocasmart.it;


import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;

/**
 * Client HTTP thật (không qua MockMvc) cho test SSE: gửi cookie phiên, token CSRF và {@code Accept:
 * text/event-stream} như frontend, đọc từng event ngay khi server gửi và có thể ngắt kết nối giữa chừng.
 */
final class SseTestClient {

	/** Một event SSE: tên và {@code data} (một dòng JSON). */
	record Event(String name, String data) {

		<T> T read(String jsonPath) {
			return JsonPath.read(data, jsonPath);
		}

	}

	/** Phản hồi đang mở: trạng thái, header và luồng event. */
	static final class Stream implements AutoCloseable {

		private final HttpResponse<InputStream> response;

		private final BufferedReader reader;

		Stream(HttpResponse<InputStream> response) {
			this.response = response;
			this.reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8));
		}

		int status() {
			return response.statusCode();
		}

		String header(String name) {
			return response.headers().firstValue(name).orElse(null);
		}

		/** Event kế tiếp, hoặc null khi server đóng stream. */
		Event next() throws IOException {
			String name = null;
			StringBuilder data = new StringBuilder();
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isEmpty()) {
					if (name != null || !data.isEmpty()) {
						return new Event(name == null ? "message" : name, data.toString());
					}
					continue;
				}
				if (line.startsWith(":")) {
					continue;
				}
				if (line.startsWith("event:")) {
					name = line.substring(6).strip();
				}
				else if (line.startsWith("data:")) {
					if (!data.isEmpty()) {
						data.append('\n');
					}
					data.append(line.substring(5).stripLeading());
				}
			}
			return null;
		}

		/** Đọc tới khi stream đóng. */
		List<Event> all() throws IOException {
			List<Event> events = new ArrayList<>();
			for (Event e = next(); e != null; e = next()) {
				events.add(e);
			}
			return events;
		}

		/** Thân của phản hồi lỗi JSON (không phải stream). */
		String body() throws IOException {
			StringBuilder out = new StringBuilder();
			int c;
			while ((c = reader.read()) != -1) {
				out.append((char) c);
			}
			return out.toString();
		}

		@Override
		public void close() {
			try {
				reader.close();
			}
			catch (IOException ex) {
				// Đóng để ngắt kết nối: lỗi khi đóng không quan trọng.
			}
		}

	}

	private final HttpClient http = HttpClient.newBuilder()
		.version(HttpClient.Version.HTTP_1_1)
		.connectTimeout(Duration.ofSeconds(5))
		.build();

	private final int port;

	private final String csrf;

	SseTestClient(int port, MockMvc mockMvc) throws Exception {
		this.port = port;
		this.csrf = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN").getValue();
	}

	/** {@code POST /api/v1/conversations/{id}/messages} với JSON thô; có thể bỏ CSRF hoặc phiên. */
	Stream post(Account account, UUID conversationId, String body) throws Exception {
		return send("POST", account, true, true, "/api/v1/conversations/" + conversationId + "/messages", body);
	}

	Stream postWithoutCsrf(Account account, UUID conversationId, String body) throws Exception {
		return send("POST", account, false, true, "/api/v1/conversations/" + conversationId + "/messages", body);
	}

	Stream postAnonymous(UUID conversationId, String body) throws Exception {
		return send("POST", null, true, false, "/api/v1/conversations/" + conversationId + "/messages", body);
	}

	Stream post(Account account, String path, String body) throws Exception {
		return send("POST", account, true, true, path, body);
	}

	/** {@code GET} thường (ví dụ {@code /auth/me}) bằng cookie phiên. */
	Stream getAs(Account account, String path) throws Exception {
		return send("GET", account, false, true, path, null);
	}

	private Stream send(String method, Account account, boolean withCsrf, boolean withSession, String path,
			String body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
			.timeout(Duration.ofSeconds(60))
			.header("Accept", method.equals("POST") ? "text/event-stream" : "application/json");
		StringBuilder cookies = new StringBuilder();
		if (withSession && account != null) {
			cookies.append("SESSION=").append(account.sessionCookie().getValue());
		}
		if (withCsrf) {
			if (!cookies.isEmpty()) {
				cookies.append("; ");
			}
			cookies.append("XSRF-TOKEN=").append(csrf);
			request.header("X-XSRF-TOKEN", csrf);
		}
		if (!cookies.isEmpty()) {
			request.header("Cookie", cookies.toString());
		}
		if (body != null) {
			request.header("Content-Type", "application/json")
				.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
		}
		else {
			request.method(method, HttpRequest.BodyPublishers.noBody());
		}
		return new Stream(http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream()));
	}

}
