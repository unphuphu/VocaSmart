package com.vocasmart.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Một nguồn thời gian dùng chung (kiến trúc mục 10). Service và domain nhận thời gian từ bean này,
 * test thay bằng {@code Clock.fixed(...)}.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
