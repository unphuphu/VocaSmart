package com.vocasmart.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bật/tắt tính năng v1.1 (kiến trúc mục 3.4). Mặc định tắt ở v1.0. */
@ConfigurationProperties("vocasmart.features")
public record FeatureProperties(boolean translation, boolean chat, boolean shadowing) {
}
