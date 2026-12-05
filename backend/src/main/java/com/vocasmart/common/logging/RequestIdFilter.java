package com.vocasmart.common.logging;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gắn {@code requestId} cho mỗi request (kiến trúc mục 13.8): nhận từ header {@code X-Request-Id} nếu hợp lệ, không
 * thì sinh UUID mới. Giá trị được đặt vào MDC để mọi dòng log của request mang theo, trả lại ở header response và xóa
 * khỏi MDC khi request kết thúc (thread có thể được dùng lại).
 */
public class RequestIdFilter extends OncePerRequestFilter {

	public static final String HEADER = "X-Request-Id";

	public static final String MDC_KEY = "requestId";

	static final String ATTRIBUTE = RequestIdFilter.class.getName() + ".requestId";

	/** Chỉ nhận giá trị ngắn, ký tự an toàn, để client không chèn được nội dung lạ vào log. */
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String requestId = resolve(request);
		request.setAttribute(ATTRIBUTE, requestId);
		response.setHeader(HEADER, requestId);
		withRequestId(requestId, request, response, chain);
	}

	/** Lượt dispatch lỗi (trang /error) dùng lại requestId của request gốc. */
	@Override
	protected void doFilterNestedErrorDispatch(HttpServletRequest request, HttpServletResponse response,
			FilterChain chain) throws ServletException, IOException {
		withRequestId(resolve(request), request, response, chain);
	}

	@Override
	protected boolean shouldNotFilterAsyncDispatch() {
		return false;
	}

	@Override
	protected boolean shouldNotFilterErrorDispatch() {
		return false;
	}

	private static void withRequestId(String requestId, HttpServletRequest request, HttpServletResponse response,
			FilterChain chain) throws ServletException, IOException {
		MDC.put(MDC_KEY, requestId);
		try {
			chain.doFilter(request, response);
		}
		finally {
			MDC.remove(MDC_KEY);
		}
	}

	private static String resolve(HttpServletRequest request) {
		Object existing = request.getAttribute(ATTRIBUTE);
		if (existing instanceof String id) {
			return id;
		}
		String header = request.getHeader(HEADER);
		if (header != null && VALID.matcher(header).matches()) {
			return header;
		}
		return UUID.randomUUID().toString();
	}

}
