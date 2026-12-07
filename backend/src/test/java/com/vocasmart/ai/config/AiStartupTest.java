package com.vocasmart.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.FakeAiGateway;
import com.vocasmart.ai.gateway.SpringAiGateway;
import com.vocasmart.common.config.ClockConfig;
import com.vocasmart.common.config.FeatureProperties;

/**
 * Nạp {@code application.yml} (và {@code application-dev.yml}) thật để kiểm tra cấu hình mặc định bind đúng và
 * ứng dụng khởi động/dừng đúng theo cờ tính năng và profile. Không cần Docker.
 */
class AiStartupTest {

	@Configuration
	@EnableConfigurationProperties(FeatureProperties.class)
	static class Features {
	}

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withInitializer(new ConfigDataApplicationContextInitializer())
		.withUserConfiguration(Features.class, ClockConfig.class, AiConfig.class, AiConfigurationValidator.class);

	@Test
	void moiTinhNangAiTatKhoiDongKhongCanKeNaoVaKhongCoCongGia() {
		runner.run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context).doesNotHaveBean(AiGateway.class);
		});
	}

	@Test
	void cauHinhMacDinhBindDungChuoiVaGia() {
		runner.run(context -> {
			AiProperties ai = context.getBean(AiProperties.class);
			assertThat(ai.chains().chat()).extracting(ChainEntry::key)
				.containsExactly("groq/openai/gpt-oss-120b", "groq/openai/gpt-oss-20b", "groq/qwen/qwen3.8-27b",
						"cloudflare/@cf/openai/gpt-oss-120b", "gemini/gemini-3.5-flash-lite");
			assertThat(ai.chains().chat()).extracting(ChainEntry::reasoningEffort)
				.containsExactly("low", "low", "none", "low", "minimal");
			List<String> geminiFirst = List.of("gemini/gemini-3.5-flash-lite", "gemini/gemini-3.5-flash",
					"groq/openai/gpt-oss-120b", "groq/qwen/qwen3.8-27b", "cloudflare/@cf/openai/gpt-oss-120b");
			assertThat(ai.chains().chatOpening()).extracting(ChainEntry::key).containsExactlyElementsOf(geminiFirst);
			assertThat(ai.chains().translation()).extracting(ChainEntry::key).containsExactlyElementsOf(geminiFirst);
			assertThat(ai.chains().translation()).extracting(ChainEntry::reasoningEffort)
				.containsExactly("minimal", "none", "low", "none", "low");
			// Mỗi mục của mọi chuỗi có đơn giá (free = 0).
			Stream.of(ai.chains().chat(), ai.chains().chatOpening(), ai.chains().translation())
				.flatMap(List::stream)
				.forEach(entry -> assertThat(ai.pricing()).containsEntry(entry.key(), new AiProperties.Price(0, 0)));
			assertThat(ai.providers().get("groq").baseUrl()).isEqualTo("https://api.groq.com/openai/v1");
			assertThat(ai.providers().get("gemini").baseUrl())
				.isEqualTo("https://generativelanguage.googleapis.com/v1beta/openai");
			assertThat(ai.providers().get("gemini").type()).isEqualTo(AiProperties.ProviderType.OPENAI_COMPATIBLE);
			assertThat(ai.providers().get("cloudflare").baseUrl())
				.isEqualTo("https://api.cloudflare.com/client/v4/accounts//ai/v1");
			assertThat(ai.providers().get("groq").quotaWindow()).isEqualTo(AiProperties.QuotaWindow.ROLLING_24H);
			assertThat(ai.providers().get("gemini").quotaResetZone()).isEqualTo("America/Los_Angeles");
			assertThat(ai.providers().get("nvidia").isDevOnly()).isTrue();
			assertThat(ai.providers()).doesNotContainKey("mistral");
			assertThat(ai.dailyCostCapUsd()).isEqualTo(0.66);
			assertThat(ai.chat().historyWindow()).isEqualTo(6);
			assertThat(ai.chat().maxOutputTokens()).isEqualTo(600);
		});
	}

	@Test
	void batChatMaThieuKeyThiKhongKhoiDong() {
		runner.withPropertyValues("vocasmart.features.chat=true").run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).rootCause()
				.isInstanceOf(AiConfigurationException.class)
				.hasMessageContaining("thiếu api-key");
		});
	}

	@Test
	void batDichChiCanKeCuaNhaCungCapTrongChuoiDich() {
		runner.withPropertyValues("vocasmart.features.translation=true", "vocasmart.ai.providers.gemini.api-key=g",
				"vocasmart.ai.providers.groq.api-key=q", "vocasmart.ai.providers.cloudflare.api-key=c",
				"vocasmart.ai.providers.cloudflare.base-url=https://example.test/accounts/x/ai/v1")
			.run(context -> assertThat(context).hasNotFailed());
	}

	@Test
	void devVoiFakeChatKhoiDongKhongCanKey() {
		runner.withPropertyValues("spring.profiles.active=dev", "vocasmart.features.chat=true",
				"vocasmart.features.translation=true")
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context).getBean(AiGateway.class).isInstanceOf(FakeAiGateway.class);
				assertThat(context.getBean(AiProperties.class).chains().chat()).hasSize(1);
			});
	}

	@Test
	void prodVoiFakeBiChan() {
		runner.withPropertyValues("spring.profiles.active=dev,prod", "vocasmart.features.chat=true")
			.run(context -> {
				assertThat(context).hasFailed();
				assertThat(context.getStartupFailure()).rootCause()
					.isInstanceOf(AiConfigurationException.class)
					.hasMessageContaining("dev-only");
			});
	}

	@Test
	void batChatVoiDuKeyTaoSpringAiGatewayVaHaTang() {
		runner.withPropertyValues("vocasmart.features.chat=true", "vocasmart.ai.providers.gemini.api-key=g",
				"vocasmart.ai.providers.groq.api-key=q", "vocasmart.ai.providers.cloudflare.api-key=c",
				"vocasmart.ai.providers.cloudflare.base-url=https://example.test/accounts/x/ai/v1")
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context).getBean(AiGateway.class).isInstanceOf(SpringAiGateway.class);
				assertThat(context).hasSingleBean(AiGateway.class);
			});
	}

	@Test
	void thieuAccountIdCloudflareThiDungKhoiDong() {
		runner.withPropertyValues("vocasmart.features.chat=true", "vocasmart.ai.providers.gemini.api-key=g",
				"vocasmart.ai.providers.groq.api-key=q", "vocasmart.ai.providers.cloudflare.api-key=c")
			.run(context -> {
				assertThat(context).hasFailed();
				assertThat(context.getStartupFailure()).rootCause()
					.isInstanceOf(AiConfigurationException.class)
					.hasMessageContaining("account id");
			});
	}

	@Test
	void bienMoiTruongGhiDeMotMucTrongChuoi() {
		// Định dạng chốt ở kiến trúc 13.7: VOCASMART_AI_CHAINS_<CHUOI>_<chỉ số>_<PROVIDER|MODEL|REASONING_EFFORT>.
		runner
			.withInitializer(ctx -> TestPropertyValues
				.of("VOCASMART_AI_CHAINS_CHAT_0_PROVIDER=groq", "VOCASMART_AI_CHAINS_CHAT_0_MODEL=openai/gpt-oss-20b",
						"VOCASMART_AI_CHAINS_CHAT_0_REASONING_EFFORT=low")
				.applyTo(ctx.getEnvironment(), TestPropertyValues.Type.SYSTEM_ENVIRONMENT))
			.run(context -> {
				List<ChainEntry> chat = context.getBean(AiProperties.class).chains().chat();
				assertThat(chat).containsExactly(new ChainEntry("groq", "openai/gpt-oss-20b", "low"));
			});
	}

}
