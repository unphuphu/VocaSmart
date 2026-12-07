package com.vocasmart.common.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.vocasmart.common.error.ApiException;

/**
 * Endpoint của tính năng đang tắt trả {@code 404 NOT_FOUND} (kiến trúc mục 3.4, 5.5). Chạy sau Spring Security (chưa
 * đăng nhập vẫn là 401, thiếu CSRF vẫn là 403) nhưng trước khi đọc tham số và body, nên tham số sai cũng chỉ thấy 404.
 * Mapping vẫn đăng ký khi tắt để danh sách endpoint (và {@code DataIsolationIT}) không đổi theo cấu hình.
 */
class FeatureGateInterceptor implements HandlerInterceptor {

	private final FeatureProperties features;

	FeatureGateInterceptor(FeatureProperties features) {
		this.features = features;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (handler instanceof HandlerMethod method) {
			RequiresFeature required = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(),
					RequiresFeature.class);
			if (required == null) {
				required = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequiresFeature.class);
			}
			if (required != null && !required.value().isEnabled(features)) {
				throw ApiException.notFound();
			}
		}
		return true;
	}

}
