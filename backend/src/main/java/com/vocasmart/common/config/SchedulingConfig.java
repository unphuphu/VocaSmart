package com.vocasmart.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bật {@code @Scheduled} (dọn {@code login_attempt}, kiến trúc mục 4.1). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SchedulingConfig {

}
