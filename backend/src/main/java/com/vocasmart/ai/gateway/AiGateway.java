package com.vocasmart.ai.gateway;

/**
 * Cổng duy nhất để service gọi AI (kiến trúc 8.1). Service không import class của Spring AI; test dùng
 * {@link FakeAiGateway}. Lỗi miền ném {@link com.vocasmart.common.error.ApiException} với mã
 * {@code AI_UNAVAILABLE} (502), {@code AI_CAPACITY_EXHAUSTED} (503) hoặc {@code AI_DISABLED} (503); hạn mức người dùng
 * ({@code AI_QUOTA_EXCEEDED}) do service hạn mức xử lý ở Task 46, không nằm ở đây.
 */
public interface AiGateway {

	/** Mở đầu hội thoại (chuỗi {@code chat-opening}, không stream). */
	ConversationOpening openConversation(String topicInput);

	/** Dịch hai chiều (chuỗi {@code translation}, không stream). */
	TranslationResult translate(String text, Direction direction);

	/**
	 * Chat stream (chuỗi {@code chat}). Chạy đồng bộ trên thread gọi và báo kết quả qua {@code listener}: nhiều lần
	 * {@code onDelta}, rồi đúng một trong {@code onComplete} hoặc {@code onError}. Chỉ chuyển nhà cung cấp trước
	 * {@code delta} đầu tiên (kiến trúc 8.6).
	 */
	void streamChat(ChatContext context, ChatStreamListener listener);

}
