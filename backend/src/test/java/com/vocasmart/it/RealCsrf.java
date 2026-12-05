package com.vocasmart.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import jakarta.servlet.http.Cookie;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Gửi token CSRF như SPA thật: lấy cookie {@code XSRF-TOKEN} từ {@code GET /auth/csrf} rồi gửi lại cookie đó cùng
 * header {@code X-XSRF-TOKEN}.
 * <p>
 * Không dùng {@code SecurityMockMvcRequestPostProcessors.csrf()}: nó thay {@code CsrfTokenRepository} của filter dùng
 * chung bằng bản lưu token trong session, làm sai kết quả của các test sau trong cùng context.
 */
public final class RealCsrf {

	private RealCsrf() {
	}

	public static RequestPostProcessor realCsrf(MockMvc mockMvc) throws Exception {
		Cookie token = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
		if (token == null) {
			throw new IllegalStateException("GET /api/v1/auth/csrf không trả cookie XSRF-TOKEN");
		}
		return request -> {
			Cookie[] existing = request.getCookies();
			Cookie[] cookies = existing == null ? new Cookie[1] : java.util.Arrays.copyOf(existing, existing.length + 1);
			cookies[cookies.length - 1] = token;
			request.setCookies(cookies);
			request.addHeader("X-XSRF-TOKEN", token.getValue());
			return request;
		};
	}

}
