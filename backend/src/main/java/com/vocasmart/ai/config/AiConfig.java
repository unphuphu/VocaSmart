package com.vocasmart.ai.config;

import java.time.Clock;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.AiUsageListener;
import com.vocasmart.ai.gateway.FakeAiGateway;
import com.vocasmart.ai.gateway.SpringAiGateway;
import com.vocasmart.ai.provider.ProviderChain;
import com.vocasmart.ai.provider.ProviderCooldownRegistry;
import com.vocasmart.ai.provider.ProviderStreamClient;

@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfig {

	static final String REAL_GATEWAY_EXPRESSION = "(${vocasmart.features.chat:false} or ${vocasmart.features.translation:false})"
			+ " and '${vocasmart.ai.providers.fake.type:}' != 'fake'";

	/**
	 * Cổng giả, chỉ có khi cấu hình khai báo nhà cung cấp {@code fake} (dev/e2e). Profile prod bị
	 * {@link AiConfigurationValidator} chặn dùng nhà cung cấp này trong chuỗi của tính năng đang bật.
	 */
	@Bean
	@ConditionalOnMissingBean(AiGateway.class)
	@ConditionalOnProperty(name = "vocasmart.ai.providers.fake.type", havingValue = "fake")
	AiGateway fakeAiGateway() {
		return new FakeAiGateway();
	}

	/**
	 * Cổng thật (Task 45) và hạ tầng của nó: chỉ tạo khi có ít nhất một tính năng AI bật và không khai báo nhà cung cấp
	 * {@code fake} (dev/e2e dùng {@link FakeAiGateway}). Điều kiện không dựa vào thứ tự bean nên không thể có hai cổng.
	 * Tắt hết tính năng AI ⇒ không có bean nào ở đây.
	 */
	@Configuration
	@ConditionalOnExpression(REAL_GATEWAY_EXPRESSION)
	static class RealGatewayConfig {

		@Bean
		AiGateway springAiGateway(AiProperties properties, ProviderChain providerChain,
				ProviderStreamClient streamClient, ObjectProvider<AiUsageListener> usageListener) {
			return new SpringAiGateway(properties, providerChain, streamClient,
					usageListener.getIfAvailable(() -> AiUsageListener.NONE));
		}

		@Bean
		@ConditionalOnMissingBean
		ProviderCooldownRegistry providerCooldownRegistry(Clock clock) {
			return new ProviderCooldownRegistry(clock);
		}

		@Bean
		@ConditionalOnMissingBean
		ProviderChain providerChain(AiProperties properties, ProviderCooldownRegistry registry) {
			return new ProviderChain(properties, registry);
		}

		@Bean
		@ConditionalOnMissingBean
		ProviderStreamClient providerStreamClient() {
			return ProviderStreamClient.create();
		}

	}

}
