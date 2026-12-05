package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static com.vocasmart.it.RealCsrf.realCsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "vocasmart.registration.invite-code=moi-ban-hoc")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthIT {

	private static final String INVITE = "moi-ban-hoc";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void csrfEndpointIssuesReadableTokenCookieAndTellsWhetherInviteIsRequired() throws Exception {
		MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.inviteRequired").value(true))
			.andReturn();
		Cookie xsrf = result.getResponse().getCookie("XSRF-TOKEN");
		assertThat(xsrf).isNotNull();
		assertThat(xsrf.isHttpOnly()).isFalse();
		assertThat(xsrf.getPath()).isEqualTo("/");
	}

	@Test
	void spaCanSendTokenReadFromCookieAsHeader() throws Exception {
		Cookie xsrf = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
		mockMvc
			.perform(post("/api/v1/auth/register").cookie(xsrf)
				.header("X-XSRF-TOKEN", xsrf.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content(registerJson("An", uniqueUsername(), "matkhau123", INVITE)))
			.andExpect(status().isCreated());
	}

	@Test
	void registerLogsUserInAndMeReturnsProfile() throws Exception {
		String username = uniqueUsername();
		MvcResult result = register("Nguyễn Văn An", username.toUpperCase(), "matkhau123", INVITE)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.displayName").value("Nguyễn Văn An"))
			.andReturn();
		Cookie session = sessionCookie(result);
		assertThat(session.isHttpOnly()).isTrue();
		assertThat(session.getDomain()).isNull();

		mockMvc.perform(get("/api/v1/auth/me").cookie(session))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("Nguyễn Văn An"))
			.andExpect(jsonPath("$.initials").value("NA"))
			.andExpect(jsonPath("$.dailyGoal").value(25))
			.andExpect(jsonPath("$.timezone").value("Asia/Ho_Chi_Minh"))
			.andExpect(jsonPath("$.theme").value("SYSTEM"))
			.andExpect(jsonPath("$.today").isString())
			.andExpect(jsonPath("$.inviteRequired").value(true))
			.andExpect(jsonPath("$.features.translation").value(false))
			.andExpect(jsonPath("$.features.chat").value(false))
			.andExpect(jsonPath("$.features.shadowing").value(false));

		String stored = jdbc.queryForObject("select username from app_user where username = ?", String.class,
				username);
		assertThat(stored).isEqualTo(username);
		String hash = jdbc.queryForObject("select password_hash from app_user where username = ?", String.class,
				username);
		assertThat(hash).startsWith("$argon2id$");
	}

	@Test
	void usernameIsTakenRegardlessOfCase() throws Exception {
		String username = uniqueUsername();
		register("An", username, "matkhau123", INVITE).andExpect(status().isCreated());
		register("An", username.toUpperCase(), "matkhau123", INVITE).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
	}

	@Test
	void wrongOrMissingInviteCodeIsRejected() throws Exception {
		register("An", uniqueUsername(), "matkhau123", "sai-ma").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("INVITE_CODE_INVALID"));
		register("An", uniqueUsername(), "matkhau123", null).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("INVITE_CODE_INVALID"));
	}

	@Test
	void invalidRegistrationFieldsReturnValidationErrorPerField() throws Exception {
		register("   ", "a b", "ngan", INVITE).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.displayName").exists())
			.andExpect(jsonPath("$.errors.username").exists())
			.andExpect(jsonPath("$.errors.password").exists());
	}

	@Test
	void malformedJsonIsValidationError() throws Exception {
		mockMvc
			.perform(post("/api/v1/auth/register").with(realCsrf(mockMvc))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{khong-phai-json"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void wrongPasswordAndUnknownUserGiveTheSameError() throws Exception {
		String username = uniqueUsername();
		register("An", username, "matkhau123", INVITE).andExpect(status().isCreated());

		login(username, "sai-mat-khau").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
		login(uniqueUsername(), "matkhau123").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void loginIsCaseInsensitiveOnUsername() throws Exception {
		String username = uniqueUsername();
		register("An", username, "matkhau123", INVITE).andExpect(status().isCreated());
		login(username.toUpperCase(), "matkhau123").andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("An"));
	}

	@Test
	void loginChangesSessionIdAndInvalidatesTheOldOne() throws Exception {
		String username = uniqueUsername();
		Cookie first = sessionCookie(
				register("An", username, "matkhau123", INVITE).andExpect(status().isCreated()).andReturn());

		MvcResult second = mockMvc
			.perform(post("/api/v1/auth/login").with(realCsrf(mockMvc))
				.cookie(first)
				.contentType(MediaType.APPLICATION_JSON)
				.content(loginJson(username, "matkhau123")))
			.andExpect(status().isOk())
			.andReturn();
		Cookie renewed = sessionCookie(second);

		assertThat(renewed.getValue()).isNotEqualTo(first.getValue());
		mockMvc.perform(get("/api/v1/auth/me").cookie(renewed)).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/auth/me").cookie(first)).andExpect(status().isUnauthorized());
	}

	@Test
	void loginRotatesCsrfToken() throws Exception {
		String username = uniqueUsername();
		register("An", username, "matkhau123", INVITE).andExpect(status().isCreated());
		Cookie before = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");

		MvcResult result = mockMvc
			.perform(post("/api/v1/auth/login").cookie(before)
				.header("X-XSRF-TOKEN", before.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content(loginJson(username, "matkhau123")))
			.andExpect(status().isOk())
			.andReturn();

		Cookie after = result.getResponse().getCookie("XSRF-TOKEN");
		assertThat(after).isNotNull();
		assertThat(after.getValue()).isNotBlank().isNotEqualTo(before.getValue());
	}

	@Test
	void logoutEndsTheSession() throws Exception {
		Cookie session = sessionCookie(register("An", uniqueUsername(), "matkhau123", INVITE).andReturn());
		mockMvc.perform(post("/api/v1/auth/logout").with(realCsrf(mockMvc)).cookie(session))
			.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/auth/me").cookie(session)).andExpect(status().isUnauthorized());
	}

	@Test
	void stateChangingRequestWithoutCsrfTokenIsRejected() throws Exception {
		mockMvc
			.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(loginJson("ai.do", "matkhau123")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
	}

	@Test
	void protectedEndpointWithoutSessionIsUnauthenticated() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	private org.springframework.test.web.servlet.ResultActions register(String displayName, String username,
			String password, String invite) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/register").with(realCsrf(mockMvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(registerJson(displayName, username, password, invite)));
	}

	private org.springframework.test.web.servlet.ResultActions login(String username, String password)
			throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").with(realCsrf(mockMvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(loginJson(username, password)));
	}

	private static Cookie sessionCookie(MvcResult result) {
		Cookie cookie = result.getResponse().getCookie("SESSION");
		assertThat(cookie).as("SESSION cookie").isNotNull();
		return cookie;
	}

	private static String uniqueUsername() {
		return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
	}

	private static String registerJson(String displayName, String username, String password, String invite) {
		return """
				{"displayName": %s, "username": %s, "password": %s, "inviteCode": %s}"""
			.formatted(quote(displayName), quote(username), quote(password), quote(invite));
	}

	private static String loginJson(String username, String password) {
		return """
				{"username": %s, "password": %s}""".formatted(quote(username), quote(password));
	}

	private static String quote(String value) {
		return value == null ? "null" : "\"" + value + "\"";
	}

}
