package com.vocasmart.ai.config;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình AI v1.1 (kiến trúc mục 8.2). Chỉ là dữ liệu; kiểm tra lúc khởi động nằm ở {@link AiConfigurationValidator}.
 * Khóa của {@code pricing} có dạng {@code provider/model}; trong YAML viết {@code "[groq/openai/gpt-oss-120b]"} vì khóa
 * chứa dấu {@code /}.
 */
@ConfigurationProperties("vocasmart.ai")
public record AiProperties(Map<String, Provider> providers, Chains chains, Map<String, Price> pricing,
		double dailyCostCapUsd, Duration attemptTimeout, Duration requestTimeout, Chat chat) {

	public AiProperties {
		providers = providers == null ? Map.of() : Map.copyOf(providers);
		chains = chains == null ? new Chains(null, null, null) : chains;
		pricing = pricing == null ? Map.of() : Map.copyOf(pricing);
		attemptTimeout = attemptTimeout == null ? Duration.ofSeconds(10) : attemptTimeout;
		requestTimeout = requestTimeout == null ? Duration.ofSeconds(30) : requestTimeout;
		chat = chat == null ? new Chat(0, 0) : chat;
	}

	/** Loại nhà cung cấp. {@code fake} trả lời mẫu cố định, không gọi mạng (chỉ dev/e2e). */
	public enum ProviderType {

		OPENAI_COMPATIBLE, GOOGLE_GENAI, FAKE

	}

	/** Cách tính cửa sổ hạn mức ngày (kiến trúc 8.6); không có Mistral nên không còn {@code monthly} (Q55). */
	public enum QuotaWindow {

		ROLLING_24H, DAILY

	}

	/**
	 * Một nhà cung cấp. {@code apiKey} có thể rỗng khi nhà cung cấp không nằm trong chuỗi của tính năng đang bật.
	 * {@code quotaResetZone} là múi giờ reset của nhà cung cấp (không theo múi giờ người dùng), chỉ có nghĩa với
	 * {@code daily}.
	 */
	public record Provider(ProviderType type, String baseUrl, String apiKey, QuotaWindow quotaWindow,
			String quotaResetZone, boolean devOnly) {

		/** Nhà cung cấp chỉ dùng được ở dev/e2e: đánh dấu {@code dev-only} hoặc loại {@code fake}. */
		public boolean isDevOnly() {
			return devOnly || type == ProviderType.FAKE;
		}

		public boolean requiresApiKey() {
			return type != ProviderType.FAKE;
		}

		@Override
		public String toString() {
			// Không bao giờ in apiKey ra log.
			return "Provider[type=" + type + ", baseUrl=" + baseUrl + ", quotaWindow=" + quotaWindow + ", devOnly="
					+ devOnly + "]";
		}

	}

	/** Một mục trong chuỗi: nhà cung cấp + model. */
	public record ChainEntry(String provider, String model) {

		/** Khóa tra {@code pricing} và ghi {@code ai_cost_daily}. */
		public String key() {
			return provider + "/" + model;
		}

	}

	public record Chains(List<ChainEntry> chat, List<ChainEntry> chatOpening, List<ChainEntry> translation) {

		public Chains {
			chat = chat == null ? List.of() : List.copyOf(chat);
			chatOpening = chatOpening == null ? List.of() : List.copyOf(chatOpening);
			translation = translation == null ? List.of() : List.copyOf(translation);
		}

	}

	/** Đơn giá USD cho 1 triệu token; gói free ghi 0. */
	public record Price(double input, double output) {
	}

	/** {@code historyWindow}: số tin gần nhất gửi kèm (Q52); {@code maxOutputTokens}: trần token đầu ra của chat. */
	public record Chat(int historyWindow, int maxOutputTokens) {

		public Chat {
			historyWindow = historyWindow <= 0 ? 6 : historyWindow;
			maxOutputTokens = maxOutputTokens <= 0 ? 600 : maxOutputTokens;
		}

	}

}
