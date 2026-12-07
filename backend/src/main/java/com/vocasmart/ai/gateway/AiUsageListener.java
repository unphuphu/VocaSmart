package com.vocasmart.ai.gateway;

/**
 * Nhận token đã dùng của các lần gọi KHÔNG stream thành công ({@code openConversation}, {@code translate}), vì
 * {@link AiGateway} chỉ trả kết quả nghiệp vụ. Task 46 ({@code AiCostGuard}) cài bean thật để ghi
 * {@code ai_cost_daily}; mặc định không làm gì. Với {@code streamChat}, usage nằm sẵn trong
 * {@link ChatStreamListener.ChatCompletion}. {@code providerModelKey} dạng {@code provider/model}, khớp
 * {@code pricing}.
 */
@FunctionalInterface
public interface AiUsageListener {

	AiUsageListener NONE = (providerModelKey, usage) -> {
	};

	void onUsage(String providerModelKey, Usage usage);

}
