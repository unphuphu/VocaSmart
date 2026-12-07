package com.vocasmart.common.config;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Đặt trên controller (hoặc method) của tính năng v1.1: khi tính năng đang tắt, {@link FeatureGateInterceptor} trả
 * {@code 404 NOT_FOUND} trước khi đọc tham số hay body (kiến trúc mục 3.4).
 */
@Target({ ElementType.TYPE, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresFeature {

	Feature value();

}
