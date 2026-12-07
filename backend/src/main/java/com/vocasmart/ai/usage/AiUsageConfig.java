package com.vocasmart.ai.usage;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AiQuotaProperties.class)
class AiUsageConfig {

}
