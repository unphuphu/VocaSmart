package com.vocasmart.ai.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.FakeAiGateway;

@Configuration
@EnableConfigurationProperties(AiProperties.class)
public class AiConfig {

	/**
	 * Cổng giả, chỉ có khi cấu hình khai báo nhà cung cấp {@code fake} (dev/e2e). Profile prod bị
	 * {@link AiConfigurationValidator} chặn dùng nhà cung cấp này trong chuỗi của tính năng đang bật. Task 45 thêm
	 * {@code SpringAiGateway} cho nhà cung cấp thật.
	 */
	@Bean
	@ConditionalOnMissingBean(AiGateway.class)
	@ConditionalOnProperty(name = "vocasmart.ai.providers.fake.type", havingValue = "fake")
	AiGateway fakeAiGateway() {
		return new FakeAiGateway();
	}

}
