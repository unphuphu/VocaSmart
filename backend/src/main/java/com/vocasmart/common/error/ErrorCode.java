package com.vocasmart.common.error;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi trả về trong {@code ProblemDetail.code} (kiến trúc mục 5.5). Frontend hiển thị câu tiếng Việt theo mã.
 */
public enum ErrorCode {

	VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
	IMPORT_INVALID(HttpStatus.BAD_REQUEST),
	UNAUTHENTICATED(HttpStatus.UNAUTHORIZED),
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
	INVITE_CODE_INVALID(HttpStatus.FORBIDDEN),
	CSRF_INVALID(HttpStatus.FORBIDDEN),
	GRAMMAR_READONLY(HttpStatus.FORBIDDEN),
	NOT_FOUND(HttpStatus.NOT_FOUND),
	USERNAME_TAKEN(HttpStatus.CONFLICT),
	CATEGORY_NAME_DUPLICATED(HttpStatus.CONFLICT),
	WORD_DUPLICATED(HttpStatus.CONFLICT),
	ITEM_ALREADY_ANSWERED(HttpStatus.CONFLICT),
	LIMIT_EXCEEDED(HttpStatus.UNPROCESSABLE_CONTENT),
	CONVERSATION_FULL(HttpStatus.UNPROCESSABLE_CONTENT),
	TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS),
	AI_QUOTA_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS),
	AI_UNAVAILABLE(HttpStatus.BAD_GATEWAY),
	AI_CAPACITY_EXHAUSTED(HttpStatus.SERVICE_UNAVAILABLE),
	AI_DISABLED(HttpStatus.SERVICE_UNAVAILABLE);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {
		this.status = status;
	}

	public HttpStatus status() {
		return status;
	}

}
