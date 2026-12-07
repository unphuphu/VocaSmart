package com.vocasmart.ai.provider;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.openai.core.JsonValue;
import com.openai.errors.OpenAIInvalidDataException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIServiceException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Chuyển lỗi của Spring AI / OpenAI SDK ({@code RateLimitException}, {@code OpenAIIoException}...) về
 * {@link ProviderException} để {@link ProviderErrorClassifier} xử lý như lỗi của client HTTP riêng. Kiến trúc 8.1: lỗi
 * {@code 429} ở gọi không stream là {@code com.openai.errors.RateLimitException} có {@code headers()} và
 * {@code body()}.
 */
public final class SpringAiErrors {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private SpringAiErrors() {
	}

	public static ProviderException map(Throwable error) {
		for (Throwable t = error; t != null; t = t.getCause()) {
			if (t instanceof ProviderException providerException) {
				return providerException;
			}
			if (t instanceof OpenAIServiceException service) {
				return ProviderException.http(service.statusCode(), headers(service), body(service.body()));
			}
			if (t instanceof OpenAIInvalidDataException || t instanceof JacksonException) {
				return ProviderException.badOutput(error);
			}
			if (t instanceof InterruptedIOException) {
				return ProviderException.timeout(error);
			}
			if (t instanceof OpenAIIoException || t instanceof IOException) {
				return ProviderException.io(error);
			}
		}
		return ProviderException.io(error);
	}

	private static Map<String, String> headers(OpenAIServiceException service) {
		Map<String, String> headers = new LinkedHashMap<>();
		service.headers().asMap().forEach((name, values) -> headers.put(name.toLowerCase(), String.join(",", values)));
		return headers;
	}

	/**
	 * JSON của thân lỗi; không đọc được ⇒ chuỗi rỗng. Với lỗi dạng {@code {"error":{...}}} (Groq, Cloudflare), SDK chỉ
	 * giữ phần bên trong {@code error}; thân dạng mảng của Gemini được giữ nguyên. {@link ProviderErrorClassifier} chấp
	 * nhận cả hai.
	 */
	private static String body(JsonValue body) {
		try {
			return JSON.writeValueAsString(body.convert(Object.class));
		}
		catch (RuntimeException ex) {
			return "";
		}
	}

}
