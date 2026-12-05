package com.vocasmart.common.error;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** Lỗi nghiệp vụ có mã; {@link GlobalExceptionHandler} chuyển thành {@code ProblemDetail}. */
public class ApiException extends RuntimeException {

	private final ErrorCode code;

	private final Duration retryAfter;

	private final Map<String, Object> properties;

	public ApiException(ErrorCode code) {
		this(code, null, Map.of());
	}

	/** Lỗi kèm thời gian chờ, trả về header {@code Retry-After} (ví dụ {@code TOO_MANY_ATTEMPTS}). */
	public ApiException(ErrorCode code, Duration retryAfter) {
		this(code, retryAfter, Map.of());
	}

	/** Lỗi kèm thuộc tính thêm vào {@code ProblemDetail}, ví dụ {@code limit} của {@code LIMIT_EXCEEDED}. */
	public ApiException(ErrorCode code, Map<String, Object> properties) {
		this(code, null, properties);
	}

	private ApiException(ErrorCode code, Duration retryAfter, Map<String, Object> properties) {
		super(code.name());
		this.code = code;
		this.retryAfter = retryAfter;
		this.properties = Map.copyOf(properties);
	}

	public static ApiException notFound() {
		return new ApiException(ErrorCode.NOT_FOUND);
	}

	public static ApiException limitExceeded(int limit) {
		return new ApiException(ErrorCode.LIMIT_EXCEEDED, Map.of("limit", limit));
	}

	public ErrorCode code() {
		return code;
	}

	public Optional<Duration> retryAfter() {
		return Optional.ofNullable(retryAfter);
	}

	public Map<String, Object> properties() {
		return properties;
	}

}
