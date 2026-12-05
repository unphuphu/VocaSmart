package com.vocasmart.it;

import static com.vocasmart.it.RealCsrf.realCsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Helper dựng tài khoản thật qua API cho integration test, dùng cho test cách ly A/B (kiến trúc mục 6.3, 12).
 *
 * <pre>
 * Account a = accounts.register();
 * mockMvc.perform(get("/api/v1/categories").with(a.session()));
 * mockMvc.perform(post("/api/v1/categories").with(a.sessionWithCsrf()).content(...));
 * </pre>
 */
public final class TestAccounts {

	private final MockMvc mockMvc;

	private final JdbcTemplate jdbc;

	public TestAccounts(MockMvc mockMvc, JdbcTemplate jdbc) {
		this.mockMvc = mockMvc;
		this.jdbc = jdbc;
	}

	/** Đăng ký tài khoản mới (tên ngẫu nhiên) và trả phiên đăng nhập. Hệ thống phải đang mở đăng ký. */
	public Account register() throws Exception {
		String username = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
		MvcResult result = mockMvc
			.perform(post("/api/v1/auth/register").with(realCsrf(mockMvc))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"displayName": "Người thử", "username": "%s", "password": "matkhau123"}""".formatted(username)))
			.andReturn();
		if (result.getResponse().getStatus() != 201) {
			throw new IllegalStateException("Đăng ký thất bại: " + result.getResponse().getContentAsString());
		}
		Cookie session = result.getResponse().getCookie("SESSION");
		UUID id = jdbc.queryForObject("select id from app_user where username = ?", UUID.class, username);
		return new Account(id, username, session, mockMvc);
	}

	public record Account(UUID id, String username, Cookie sessionCookie, MockMvc mockMvc) {

		/** Gửi kèm cookie phiên (đủ cho GET). */
		public RequestPostProcessor session() {
			return request -> {
				addCookie(request, sessionCookie);
				return request;
			};
		}

		/** Gửi kèm cookie phiên và token CSRF thật (cho POST/PUT/PATCH/DELETE). */
		public RequestPostProcessor sessionWithCsrf() throws Exception {
			RequestPostProcessor csrf = realCsrf(mockMvc);
			return request -> csrf.postProcessRequest(session().postProcessRequest(request));
		}

		public MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) throws Exception {
			return builder.with(sessionWithCsrf()).contentType(MediaType.APPLICATION_JSON).content(body);
		}

		private static void addCookie(org.springframework.mock.web.MockHttpServletRequest request, Cookie cookie) {
			Cookie[] existing = request.getCookies();
			Cookie[] cookies = existing == null ? new Cookie[1] : java.util.Arrays.copyOf(existing, existing.length + 1);
			cookies[cookies.length - 1] = cookie;
			request.setCookies(cookies);
		}

	}

}
