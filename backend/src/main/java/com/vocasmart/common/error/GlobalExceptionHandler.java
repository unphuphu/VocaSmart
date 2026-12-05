package com.vocasmart.common.error;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.validation.method.ParameterValidationResult;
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
		ResponseEntity<ProblemDetail> response = problem(ex.code());
		ex.properties().forEach(response.getBody()::setProperty);
		return ex.retryAfter()
			.map(wait -> ResponseEntity.status(response.getStatusCode())
				.header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds(wait)))
				.body(response.getBody()))
			.orElse(response);
	}

	/** {@code Retry-After} là số giây nguyên: làm tròn lên, tối thiểu 1 giây. */
	static long retryAfterSeconds(Duration wait) {
		long seconds = wait.toSeconds() + (wait.toNanosPart() > 0 ? 1 : 0);
		return Math.max(1, seconds);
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

	/** Ràng buộc trên tham số query (ví dụ {@code @Max(50) size}) ⇒ 400, {@code errors} theo tên tham số. */
	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ProblemDetail> handleInvalidParameters(HandlerMethodValidationException ex) {
		Map<String, String> errors = new LinkedHashMap<>();
		for (ParameterValidationResult result : ex.getParameterValidationResults()) {
			String name = result.getMethodParameter().getParameterName();
			result.getResolvableErrors().stream().findFirst().ifPresent(error -> {
				String[] codes = error.getCodes();
				errors.putIfAbsent(name, codes == null || codes.length == 0 ? "Invalid" : codes[codes.length - 1]);
			});
		}
		ResponseEntity<ProblemDetail> response = problem(ErrorCode.VALIDATION_ERROR);
		response.getBody().setProperty("errors", errors);
		return response;
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class })
	ResponseEntity<ProblemDetail> handleUnreadableBody(Exception ex) {
		return problem(ErrorCode.VALIDATION_ERROR);
	}

	/** Thiếu tham số query bắt buộc (ví dụ {@code /search} không có {@code q}) ⇒ 400, {@code errors} theo tên tham số. */
	@ExceptionHandler(MissingServletRequestParameterException.class)
	ResponseEntity<ProblemDetail> handleMissingParameter(MissingServletRequestParameterException ex) {
		ResponseEntity<ProblemDetail> response = problem(ErrorCode.VALIDATION_ERROR);
		response.getBody().setProperty("errors", Map.of(ex.getParameterName(), "Missing"));
		return response;
	}

	@ExceptionHandler({ NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class })
	ResponseEntity<ProblemDetail> handleNotFound(Exception ex) {
		return problem(ErrorCode.NOT_FOUND);
	}

	/** ID trên đường dẫn sai định dạng ⇒ 404 (như không tồn tại); tham số query sai giá trị ⇒ 400. */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		if (ex.getParameter().hasParameterAnnotation(PathVariable.class)) {
			return problem(ErrorCode.NOT_FOUND);
		}
		ResponseEntity<ProblemDetail> response = problem(ErrorCode.VALIDATION_ERROR);
		response.getBody().setProperty("errors", Map.of(ex.getName(), "TypeMismatch"));
		return response;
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
