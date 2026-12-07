package com.vocasmart.ai.provider;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.vocasmart.ai.config.AiProperties;
import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.config.AiProperties.Chains;
import com.vocasmart.ai.config.AiProperties.Chat;
import com.vocasmart.ai.config.AiProperties.Price;
import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.ai.config.AiProperties.ProviderType;
import com.vocasmart.ai.config.AiProperties.QuotaWindow;

/** Cấu hình mẫu giống production (3 nhà cung cấp) cho các test của chuỗi. */
final class ProviderTestSupport {

	static final String KEY = "secret-api-key-value";

	static final ChainEntry GROQ_120B = new ChainEntry("groq", "openai/gpt-oss-120b", "low");

	static final ChainEntry GROQ_20B = new ChainEntry("groq", "openai/gpt-oss-20b", "low");

	static final ChainEntry GEMINI_LITE = new ChainEntry("gemini", "gemini-3.5-flash-lite", "minimal");

	static final ChainEntry CLOUDFLARE = new ChainEntry("cloudflare", "@cf/openai/gpt-oss-120b", "low");

	private ProviderTestSupport() {
	}

	static Provider provider(String baseUrl, QuotaWindow window, String zone) {
		return new Provider(ProviderType.OPENAI_COMPATIBLE, baseUrl, KEY, window, zone, false);
	}

	static AiProperties properties(Duration attemptTimeout, Duration requestTimeout) {
		return new AiProperties(
				Map.of("groq", provider("https://groq.test/v1", QuotaWindow.ROLLING_24H, null), "gemini",
						provider("https://gemini.test/v1beta/openai", QuotaWindow.DAILY, "America/Los_Angeles"),
						"cloudflare", provider("https://cf.test/v1", QuotaWindow.DAILY, "UTC")),
				new Chains(List.of(GROQ_120B), List.of(), List.of()),
				Map.of(GROQ_120B.key(), new Price(0, 0)), 0.66, attemptTimeout, requestTimeout, new Chat(6, 600));
	}

}
