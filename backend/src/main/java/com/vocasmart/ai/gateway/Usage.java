package com.vocasmart.ai.gateway;

/**
 * Token đã dùng của một lần gọi, để tính chi phí theo {@code pricing} (Task 46). {@code neurons} chỉ Cloudflare báo
 * ({@code usage.neurons}, kiến trúc 8.6), nhà cung cấp khác là 0.
 */
public record Usage(long inputTokens, long outputTokens, double neurons) {

	public Usage(long inputTokens, long outputTokens) {
		this(inputTokens, outputTokens, 0);
	}

	/**
	 * Dựng từ số liệu thô của nhà cung cấp. Token đầu ra tính theo {@code total - prompt} khi lớn hơn
	 * {@code completion}: Gemini không gộp token suy luận vào {@code completion_tokens} nhưng có gộp vào
	 * {@code total_tokens} (kiến trúc 8.1); với Groq hai cách bằng nhau.
	 */
	public static Usage of(long promptTokens, long completionTokens, long totalTokens, double neurons) {
		long prompt = Math.max(0, promptTokens);
		long output = Math.max(Math.max(0, completionTokens), totalTokens > 0 ? totalTokens - prompt : 0);
		return new Usage(prompt, output, Math.max(0, neurons));
	}

}
