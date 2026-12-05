package com.vocasmart.common.error;

import java.time.Duration;
import java.util.Optional;

/** Lỗi nghiệp vụ có mã; {@link GlobalExceptionHandler} chuyển thành {@code ProblemDetail}. */
public class ApiException extends RuntimeException {

	private final ErrorCode code;

	private final Duration retryAfter;

	public ApiException(ErrorCode code) {
		this(code, null);
	}

	/** Lỗi kèm thời gian chờ, trả về header {@code Retry-After} (ví dụ {@code TOO_MANY_ATTEMPTS}). */
	public ApiException(ErrorCode code, Duration retryAfter) {
		super(code.name());
		this.code = code;
		this.retryAfter = retryAfter;
	}

	public ErrorCode code() {
		return code;
	}

	public Optional<Duration> retryAfter() {
		return Optional.ofNullable(retryAfter);
	}

}
