package com.vocasmart.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.FakeAiGateway;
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
		.withUserConfiguration(Features.class, AiConfig.class, AiConfigurationValidator.class);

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
			assertThat(ai.chains().chat()).hasSize(4);
			assertThat(ai.chains().chat().get(0).key()).isEqualTo("groq/openai/gpt-oss-120b");
			assertThat(ai.chains().chatOpening().get(0).provider()).isEqualTo("gemini");
			assertThat(ai.chains().translation()).hasSize(4);
			assertThat(ai.chains().chat().get(3).key()).isEqualTo("cloudflare/@cf/meta/llama-3.3-70b-instruct-fp8-fast");
			assertThat(ai.pricing()).containsKeys("groq/openai/gpt-oss-120b", "groq/qwen/qwen3.8-27b",
					"cloudflare/@cf/meta/llama-3.3-70b-instruct-fp8-fast");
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
				"vocasmart.ai.providers.groq.api-key=q", "vocasmart.ai.providers.cloudflare.api-key=c")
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

}
