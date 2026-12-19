package com.vocasmart.it;

import static com.vocasmart.it.RealCsrf.realCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;

/**
 * Cài đặt, đổi mật khẩu, xóa tài khoản (PLAN Task 30): chỉ sửa trường được gửi, giới hạn độ dài, múi giờ IANA,
 * phiên khác bị hủy khi đổi mật khẩu, xóa tài khoản xóa sạch dữ liệu ở mọi bảng và mọi phiên, CSRF, 401.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserSettingsIT {

	private static final String SETTINGS = "/api/v1/users/me/settings";

	private static final String PASSWORD = "/api/v1/users/me/password";

	private static final String ME = "/api/v1/users/me";

	private static final String PRESENT_SIMPLE = "00000000-0000-4000-a000-000000000001";

	/** Mật khẩu mà {@link TestAccounts#register()} dùng. */
	private static final String OLD_PASSWORD = "matkhau123";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	private Account a;

	private Account b;

	@BeforeEach
	void setUp() throws Exception {
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
	}

	// ---------------------------------------------------------------- PATCH /users/me/settings

	@Test
	void patchChangesOnlyTheFieldsSent() throws Exception {
		mockMvc.perform(a.json(patch(SETTINGS), """
				{"dailyGoal": 40}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.dailyGoal").value(40))
			.andExpect(jsonPath("$.displayName").value("Người thử"))
			.andExpect(jsonPath("$.timezone").value("Asia/Ho_Chi_Minh"))
			.andExpect(jsonPath("$.theme").value("SYSTEM"));

		mockMvc.perform(a.json(patch(SETTINGS), """
				{"displayName": "  Trần Thị Bình  ", "timezone": "America/New_York", "theme": "DARK"}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("Trần Thị Bình"))
			.andExpect(jsonPath("$.initials").value("TB"))
			.andExpect(jsonPath("$.dailyGoal").value(40))
			.andExpect(jsonPath("$.timezone").value("America/New_York"))
			.andExpect(jsonPath("$.theme").value("DARK"))
			.andExpect(jsonPath("$.today").isString())
			.andExpect(jsonPath("$.features").exists());

		mockMvc.perform(a.json(patch(SETTINGS), "{}")).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/auth/me").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("Trần Thị Bình"))
			.andExpect(jsonPath("$.dailyGoal").value(40))
			.andExpect(jsonPath("$.timezone").value("America/New_York"))
			.andExpect(jsonPath("$.theme").value("DARK"));

		Map<String, Object> row = userRow(a.id());
		assertThat(row).containsEntry("display_name", "Trần Thị Bình")
			.containsEntry("daily_goal", 40)
			.containsEntry("timezone", "America/New_York")
			.containsEntry("theme", "DARK");
		// Người khác không bị ảnh hưởng.
		assertThat(userRow(b.id())).containsEntry("daily_goal", 25).containsEntry("theme", "SYSTEM");
	}

	@Test
	void boundaryValuesAreAccepted() throws Exception {
		String sixty = "a".repeat(60);
		mockMvc.perform(a.json(patch(SETTINGS), """
				{"displayName": "%s", "dailyGoal": 1, "theme": "LIGHT", "timezone": "UTC"}""".formatted(sixty)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value(sixty))
			.andExpect(jsonPath("$.dailyGoal").value(1))
			.andExpect(jsonPath("$.theme").value("LIGHT"))
			.andExpect(jsonPath("$.timezone").value("UTC"));
		mockMvc.perform(a.json(patch(SETTINGS), """
				{"displayName": "B", "dailyGoal": 200, "theme": "SYSTEM"}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("B"))
			.andExpect(jsonPath("$.dailyGoal").value(200));
	}

	@Test
	void invalidSettingsAreRejectedAndNothingChanges() throws Exception {
		invalidSetting("{\"displayName\": \"   \"}", "displayName", "Size");
		invalidSetting("{\"displayName\": \"%s\"}".formatted("a".repeat(61)), "displayName", "Size");
		invalidSetting("{\"dailyGoal\": 0}", "dailyGoal", "Min");
		invalidSetting("{\"dailyGoal\": 201}", "dailyGoal", "Max");
		invalidSetting("{\"timezone\": \"Mars/Olympus\"}", "timezone", "IanaTimezone");
		invalidSetting("{\"timezone\": \"+07:00\"}", "timezone", "IanaTimezone");
		invalidSetting("{\"timezone\": \"GMT+7\"}", "timezone", "IanaTimezone");
		invalidSetting("{\"timezone\": \"\"}", "timezone", "IanaTimezone");
		// Một trường sai thì cả request bị từ chối, kể cả trường hợp lệ đi kèm.
		invalidSetting("{\"dailyGoal\": 50, \"timezone\": \"Asia/Hà_Nội\"}", "timezone", "IanaTimezone");

		mockMvc.perform(a.json(patch(SETTINGS), "{\"theme\": \"PURPLE\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		mockMvc.perform(a.json(patch(SETTINGS), "{\"dailyGoal\": \"nhieu\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		assertThat(userRow(a.id())).containsEntry("display_name", "Người thử")
			.containsEntry("daily_goal", 25)
			.containsEntry("timezone", "Asia/Ho_Chi_Minh")
			.containsEntry("theme", "SYSTEM");
	}

	// ---------------------------------------------------------------- POST /users/me/password

	@Test
	void changePasswordKeepsCurrentSessionAndLogsOutOtherSessions() throws Exception {
		Cookie other = login(a.username(), OLD_PASSWORD);
		Cookie bSession = b.sessionCookie();
		assertThat(sessionCount(a.id())).isEqualTo(2);

		changePassword(a, OLD_PASSWORD, "matkhaumoi456").andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/auth/me").with(a.session())).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/auth/me").cookie(other))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		// Phiên của người khác không bị đụng tới.
		mockMvc.perform(get("/api/v1/auth/me").cookie(bSession)).andExpect(status().isOk());
		assertThat(sessionCount(a.id())).isEqualTo(1);

		loginRequest(a.username(), OLD_PASSWORD).andExpect(status().isUnauthorized());
		loginRequest(a.username(), "matkhaumoi456").andExpect(status().isOk());
		assertThat(jdbc.queryForObject("select password_hash from app_user where id = ?", String.class, a.id()))
			.startsWith("$argon2id$");
	}

	@Test
	void wrongCurrentPasswordIsRejectedAndChangesNothing() throws Exception {
		Cookie other = login(a.username(), OLD_PASSWORD);
		String hashBefore = passwordHash(a.id());

		changePassword(a, "sai-mat-khau", "matkhaumoi456").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.currentPassword").value("Incorrect"));

		assertThat(passwordHash(a.id())).isEqualTo(hashBefore);
		mockMvc.perform(get("/api/v1/auth/me").cookie(other)).andExpect(status().isOk());
		loginRequest(a.username(), OLD_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void newPasswordMustBeEightToOneHundredTwentyEightCharacters() throws Exception {
		changePassword(a, OLD_PASSWORD, "ngan123").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.newPassword").value("Size"));
		changePassword(a, OLD_PASSWORD, "x".repeat(129)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.newPassword").value("Size"));
		mockMvc.perform(a.json(post(PASSWORD), "{\"currentPassword\": \"matkhau123\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.newPassword").value("NotNull"));
		changePassword(a, OLD_PASSWORD, "x".repeat(128)).andExpect(status().isNoContent());
		loginRequest(a.username(), "x".repeat(128)).andExpect(status().isOk());
	}

	// ---------------------------------------------------------------- DELETE /users/me

	@Test
	void wrongPasswordDoesNotDeleteAccount() throws Exception {
		populate(a);
		Map<String, Integer> before = userRowCounts(a.id());

		deleteAccount(a, "sai-mat-khau").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.password").value("Incorrect"));
		mockMvc.perform(a.json(delete(ME), "{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.password").value("NotNull"));

		assertThat(jdbc.queryForObject("select count(*) from app_user where id = ?", Integer.class, a.id()))
			.isEqualTo(1);
		assertThat(userRowCounts(a.id())).isEqualTo(before);
		mockMvc.perform(get("/api/v1/auth/me").with(a.session())).andExpect(status().isOk());
	}

	@Test
	void deleteAccountRemovesEveryRowOfTheUserAndEverySession() throws Exception {
		populate(a);
		populate(b);
		Cookie other = login(a.username(), OLD_PASSWORD);
		List<UUID> reviewSessions = jdbc.queryForList("select id from review_session where user_id = ?", UUID.class,
				a.id());

		// Trước khi xóa: mọi bảng có cột chủ sở hữu đều có dữ liệu của A, để phép kiểm tra bên dưới có ý nghĩa.
		Map<String, Integer> before = userRowCounts(a.id());
		assertThat(before).isNotEmpty().allSatisfy((table, count) -> assertThat(count).as(table).isPositive());
		assertThat(itemCount(reviewSessions)).isPositive();
		assertThat(loginAttemptCount(a.username())).isPositive();
		assertThat(sessionCount(a.id())).isEqualTo(2);
		Map<String, Integer> bBefore = userRowCounts(b.id());

		MvcResult result = deleteAccount(a, OLD_PASSWORD).andExpect(status().isNoContent()).andReturn();

		Cookie clearedSession = result.getResponse().getCookie("SESSION");
		assertThat(clearedSession).isNotNull();
		assertThat(clearedSession.getMaxAge()).isZero();
		Cookie clearedCsrf = result.getResponse().getCookie("XSRF-TOKEN");
		assertThat(clearedCsrf).isNotNull();
		assertThat(clearedCsrf.getMaxAge()).isZero();

		assertThat(jdbc.queryForObject("select count(*) from app_user where id = ?", Integer.class, a.id()))
			.isZero();
		assertThat(userRowCounts(a.id())).allSatisfy((table, count) -> assertThat(count).as(table).isZero());
		assertThat(itemCount(reviewSessions)).isZero();
		assertThat(loginAttemptCount(a.username())).isZero();
		assertThat(sessionCount(a.id())).isZero();

		mockMvc.perform(get("/api/v1/auth/me").with(a.session())).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/auth/me").cookie(other)).andExpect(status().isUnauthorized());
		loginRequest(a.username(), OLD_PASSWORD).andExpect(status().isUnauthorized());

		// Dữ liệu và phiên của B còn nguyên.
		assertThat(userRowCounts(b.id())).isEqualTo(bBefore);
		mockMvc.perform(get("/api/v1/auth/me").with(b.session())).andExpect(status().isOk());
		// Thì hệ thống (không có chủ) vẫn còn.
		assertThat(jdbc.queryForObject("select count(*) from grammar_topic where kind = 'TENSE'", Integer.class))
			.isEqualTo(12);
		// Bài Shadowing là dữ liệu chung nên vẫn còn; chỉ lượt luyện của A bị xóa.
		assertThat(jdbc.queryForObject("select count(*) from shadowing_lesson", Integer.class)).isPositive();
		// Tin nhắn của A bị xóa theo hội thoại; của B còn nguyên.
		String messagesOf = """
				select count(*) from chat_message m join conversation c on c.id = m.conversation_id
				where c.user_id = ?""";
		assertThat(jdbc.queryForObject(messagesOf, Integer.class, a.id())).isZero();
		assertThat(jdbc.queryForObject(messagesOf, Integer.class, b.id())).isPositive();
	}

	// ---------------------------------------------------------------- CSRF, 401

	@Test
	void mutationsWithoutCsrfAreRejected() throws Exception {
		withoutCsrf(patch(SETTINGS), "{\"dailyGoal\": 30}");
		withoutCsrf(post(PASSWORD), "{\"currentPassword\": \"matkhau123\", \"newPassword\": \"matkhaumoi456\"}");
		withoutCsrf(delete(ME), "{\"password\": \"matkhau123\"}");

		assertThat(userRow(a.id())).containsEntry("daily_goal", 25);
		loginRequest(a.username(), OLD_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void anonymousCallsAreUnauthenticated() throws Exception {
		anonymous(patch(SETTINGS), "{\"dailyGoal\": 30}");
		anonymous(post(PASSWORD), "{\"currentPassword\": \"matkhau123\", \"newPassword\": \"matkhaumoi456\"}");
		anonymous(delete(ME), "{\"password\": \"matkhau123\"}");
	}

	// ---------------------------------------------------------------- helpers

	private void invalidSetting(String body, String field, String constraint) throws Exception {
		mockMvc.perform(a.json(patch(SETTINGS), body))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors." + field).value(constraint));
	}

	private void withoutCsrf(MockHttpServletRequestBuilder builder, String body) throws Exception {
		mockMvc.perform(builder.with(a.session()).contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
	}

	private void anonymous(MockHttpServletRequestBuilder builder, String body) throws Exception {
		mockMvc.perform(builder.with(realCsrf(mockMvc)).contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	private ResultActions changePassword(Account account, String current, String next) throws Exception {
		return mockMvc.perform(account.json(post(PASSWORD), """
				{"currentPassword": "%s", "newPassword": "%s"}""".formatted(current, next)));
	}

	private ResultActions deleteAccount(Account account, String password) throws Exception {
		return mockMvc.perform(account.json(delete(ME), """
				{"password": "%s"}""".formatted(password)));
	}

	private ResultActions loginRequest(String username, String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").with(realCsrf(mockMvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"username": "%s", "password": "%s"}""".formatted(username, password)));
	}

	/** Đăng nhập thêm một lần, như từ thiết bị khác, và trả cookie phiên mới. */
	private Cookie login(String username, String password) throws Exception {
		Cookie session = loginRequest(username, password).andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getCookie("SESSION");
		assertThat(session).isNotNull();
		return session;
	}

	/** Tạo dữ liệu ở mọi bảng của người dùng qua API: danh mục, từ, phiên ôn + câu trả lời, ngày học, ngữ pháp. */
	private void populate(Account account) throws Exception {
		String category = JsonPath.read(mockMvc.perform(account.json(post("/api/v1/categories"), """
				{"name": "Du lịch"}"""))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.id");
		mockMvc.perform(account.json(post("/api/v1/words"), """
				{"categoryId": "%s", "term": "airport", "meaning": "sân bay"}""".formatted(category)))
			.andExpect(status().isCreated());

		String session = JsonPath.read(mockMvc.perform(account.json(post("/api/v1/review-sessions"), """
				{"mode": "DAILY", "scope": "DUE_TODAY", "categoryId": null}"""))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.id");
		String item = JsonPath.read(mockMvc.perform(get("/api/v1/review-sessions/" + session).with(account.session()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.current.itemId");
		mockMvc.perform(account.json(post("/api/v1/review-sessions/" + session + "/answers"), """
				{"itemId": "%s", "answerText": "sân bay"}""".formatted(item)))
			.andExpect(status().isOk());

		mockMvc.perform(account.json(post("/api/v1/grammar"), """
				{"title": "Câu điều kiện loại 2 (Second Conditional)",
				 "formula": "If + S + V2/ed, S + would + V-inf",
				 "description": "Giả định trái với hiện tại.",
				 "example": "If I were you, I would study harder.",
				 "status": "REVIEWING"}"""))
			.andExpect(status().isCreated());
		mockMvc.perform(account.json(put("/api/v1/grammar/" + PRESENT_SIMPLE + "/progress"), """
				{"status": "LEARNED"}"""))
			.andExpect(status().isOk());

		// Shadowing (v1.1) chưa có API (Task 39): ghi thẳng một bài chung và một lượt luyện của người dùng.
		UUID lesson = jdbc.queryForObject("""
				insert into shadowing_lesson (topic, title, sort_order)
				select 'DAILY', 'Bài thử xóa tài khoản', coalesce(max(sort_order), 0) + 1
				from shadowing_lesson where topic = 'DAILY'
				returning id""", UUID.class);
		jdbc.update("""
				insert into shadowing_attempt
				    (user_id, lesson_id, pronunciation_score, speed_score, total_score, sentences_practiced)
				values (?, ?, 80, 70, 75, 3)""", account.id(), lesson);

		// Chat AI (v1.1) chưa có API (Task 49): ghi thẳng một hội thoại, một tin nhắn và hạn mức trong ngày.
		UUID conversation = jdbc.queryForObject("""
				insert into conversation (user_id, topic_input, topic_en, topic_vi, character_name, message_count)
				values (?, 'du lịch', 'Travel', 'Du lịch', 'Tom', 1)
				returning id""", UUID.class, account.id());
		jdbc.update("insert into chat_message (conversation_id, role, content) values (?, 'USER', 'Hello')",
				conversation);
		jdbc.update("insert into ai_usage_daily (user_id, day, chat_count) values (?, current_date, 1)",
				account.id());

		// Nhập bài học (Phase 9) chưa có API (Task 57, 59): ghi thẳng một buổi học và một lần nhập.
		UUID studyLesson = jdbc.queryForObject("""
				insert into lesson (user_id, session_number, title) values (?, 1, 'Giới thiệu bản thân')
				returning id""", UUID.class, account.id());
		jdbc.update("""
				insert into import_batch (user_id, lesson_id, source, content_hash)
				values (?, ?, 'mistral', repeat('a', 64))""", account.id(), studyLesson);
		// Bài tập soạn sẵn của buổi (V10, Task 63).
		jdbc.update("""
				insert into lesson_exercise (user_id, lesson_id, position, skill, question, options, answer)
				values (?, ?, 0, 'GRAMMAR', 'All ___ must sign.', E'apply\\napplicants', 1)""", account.id(),
				studyLesson);
	}

	/**
	 * Số dòng của người dùng trong mọi bảng {@code public} có cột chủ sở hữu ({@code user_id}, {@code owner_user_id}).
	 * Đọc danh sách bảng từ {@code information_schema} để bảng mới thêm sau này cũng được kiểm tra.
	 */
	private Map<String, Integer> userRowCounts(UUID userId) {
		List<Map<String, Object>> columns = jdbc.queryForList("""
				select table_name, column_name from information_schema.columns
				where table_schema = 'public' and column_name in ('user_id', 'owner_user_id')
				order by table_name""");
		Map<String, Integer> counts = new java.util.TreeMap<>();
		for (Map<String, Object> column : columns) {
			String table = (String) column.get("table_name");
			String owner = (String) column.get("column_name");
			counts.put(table, jdbc.queryForObject(
					"select count(*) from public.\"" + table + "\" where \"" + owner + "\" = ?", Integer.class,
					userId));
		}
		return counts;
	}

	private int itemCount(List<UUID> reviewSessions) {
		int total = 0;
		for (UUID id : reviewSessions) {
			total += jdbc.queryForObject("select count(*) from review_session_item where session_id = ?",
					Integer.class, id);
		}
		return total;
	}

	private int loginAttemptCount(String username) {
		return jdbc.queryForObject("select count(*) from login_attempt where username_key = ?", Integer.class,
				username);
	}

	private int sessionCount(UUID userId) {
		return jdbc.queryForObject("select count(*) from spring_session where principal_name = ?", Integer.class,
				userId.toString());
	}

	private Map<String, Object> userRow(UUID userId) {
		return jdbc.queryForMap("select display_name, daily_goal, timezone, theme from app_user where id = ?", userId);
	}

	private String passwordHash(UUID userId) {
		return jdbc.queryForObject("select password_hash from app_user where id = ?", String.class, userId);
	}

}
