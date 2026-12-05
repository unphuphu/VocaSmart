package com.vocasmart.common.security;

import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;

/**
 * Lỗi phát sinh trong filter của Spring Security đi qua cùng {@code GlobalExceptionHandler} với lỗi trong
 * controller, để mọi response lỗi có cùng dạng {@code ProblemDetail}.
 */
public final class ProblemResponses {

	private ProblemResponses() {
	}

	public static AuthenticationEntryPoint unauthenticated(HandlerExceptionResolver resolver) {
		return (request, response, ex) -> resolver.resolveException(request, response, null,
				new ApiException(ErrorCode.UNAUTHENTICATED));
	}

	/** Người dùng đã đăng nhập chỉ bị từ chối vì CSRF; các trường hợp khác coi như không tồn tại (404). */
	public static AccessDeniedHandler accessDenied(HandlerExceptionResolver resolver) {
		return (request, response, ex) -> resolver.resolveException(request, response, null,
				new ApiException(ex instanceof CsrfException ? ErrorCode.CSRF_INVALID : ErrorCode.NOT_FOUND));
	}

}
