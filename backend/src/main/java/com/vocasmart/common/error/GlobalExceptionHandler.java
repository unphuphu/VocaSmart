package com.vocasmart.common.error;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Mọi lỗi trả về RFC 9457 {@code ProblemDetail} kèm {@code code} và, với lỗi dữ liệu, {@code errors} theo trường
 * (kiến trúc mục 5.1). Câu hiển thị do frontend chọn theo {@code code}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ProblemDetail> handleApi(ApiException ex) {
		return problem(ex.code());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ProblemDetail> handleInvalidBody(MethodArgumentNotValidException ex) {
		Map<String, String> errors = new LinkedHashMap<>();
		for (FieldError error : ex.getBindingResult().getFieldErrors()) {
			errors.putIfAbsent(error.getField(), error.getCode());
		}
		ResponseEntity<ProblemDetail> response = problem(ErrorCode.VALIDATION_ERROR);
		response.getBody().setProperty("errors", errors);
		return response;
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class })
	ResponseEntity<ProblemDetail> handleUnreadableBody(Exception ex) {
		return problem(ErrorCode.VALIDATION_ERROR);
	}

	@ExceptionHandler({ NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class })
	ResponseEntity<ProblemDetail> handleNotFound(Exception ex) {
		return problem(ErrorCode.NOT_FOUND);
	}

	@ExceptionHandler(CsrfException.class)
	ResponseEntity<ProblemDetail> handleCsrf(CsrfException ex) {
		return problem(ErrorCode.CSRF_INVALID);
	}

	static ResponseEntity<ProblemDetail> problem(ErrorCode code) {
		ProblemDetail body = ProblemDetail.forStatus(code.status());
		body.setProperty("code", code.name());
		return ResponseEntity.status(code.status()).body(body);
	}

}
