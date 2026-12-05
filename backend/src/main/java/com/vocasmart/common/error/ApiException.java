package com.vocasmart.common.error;

/** Lỗi nghiệp vụ có mã; {@link GlobalExceptionHandler} chuyển thành {@code ProblemDetail}. */
public class ApiException extends RuntimeException {

	private final ErrorCode code;

	public ApiException(ErrorCode code) {
		super(code.name());
		this.code = code;
	}

	public ErrorCode code() {
		return code;
	}

}
