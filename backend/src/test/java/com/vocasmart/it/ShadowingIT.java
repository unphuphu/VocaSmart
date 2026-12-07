package com.vocasmart.it;

import static com.vocasmart.it.RealCsrf.realCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.both;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;

/**
 * API Shadowing (PLAN Task 39, PRD 4.8, kiến trúc mục 5.3, Q34): danh sách và chi tiết bài seed V6, nộp điểm (backend
 * tính trung bình), lượt gần nhất của chính người dùng, cách ly A/B, 401, CSRF. Bật cờ {@code shadowing}; khi tắt cờ
 * xem {@link ShadowingDisabledIT}. Cùng cấu hình với {@link DataIsolationIT} nên dùng chung context.
 */
@SpringBootTest(properties = "vocasmart.features.shadowing=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ShadowingIT {

	static final String BASE = "/api/v1/shadowing/lessons";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	private Account a;

	private Account b;

	/** Bài "Daily Stand-up Meeting" (OFFICE, thứ tự 1). */
	private UUID office1;

	/** Số câu của {@link #office1} (seed V6: 6 câu). */
	private int office1Sentences;

	@BeforeEach
	void setUp() throws Exception {
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
		office1 = lessonId(jdbc, "OFFICE", 1);
		office1Sentences = jdbc.queryForObject("select count(*) from shadowing_sentence where lesson_id = ?",
				Integer.class, office1);
	}

	@Test
	void listsAllLessonsByTopicThenSortOrderWithSentenceStats() throws Exception {
		Map<String, Object> stats = jdbc.queryForMap("""
				select count(*) as sentences, sum(duration_ms) as duration from shadowing_sentence where lesson_id = ?""",
				office1);
		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(9))
			.andExpect(jsonPath("$.items[*].topic").value(contains("OFFICE", "OFFICE", "OFFICE", "IELTS", "IELTS",
					"IELTS", "DAILY", "DAILY", "DAILY")))
			.andExpect(jsonPath("$.items[0].id").value(office1.toString()))
			.andExpect(jsonPath("$.items[0].title").value("Daily Stand-up Meeting"))
			.andExpect(jsonPath("$.items[0].accent").value("en-US"))
			.andExpect(jsonPath("$.items[0].sentenceCount").value(((Number) stats.get("sentences")).intValue()))
			.andExpect(jsonPath("$.items[0].durationMs").value(((Number) stats.get("duration")).intValue()))
			.andExpect(jsonPath("$.items[*].sentenceCount")
				.value(everyItem(both(greaterThanOrEqualTo(4)).and(lessThanOrEqualTo(8)))))
			.andExpect(jsonPath("$.items[*].lastAttempt").value(everyItem(nullValue())));
	}

	@Test
	void filtersByTopic() throws Exception {
		mockMvc.perform(get(BASE).param("topic", "DAILY").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].topic").value(contains("DAILY", "DAILY", "DAILY")))
			.andExpect(jsonPath("$.items[*].title")
				.value(contains("Ordering at a Cafe", "Asking for Directions", "Making Weekend Plans")));
	}

	@Test
	void unknownTopicIs400() throws Exception {
		mockMvc.perform(get(BASE).param("topic", "MOVIES").with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.topic").value("TypeMismatch"));
	}

	@Test
	void detailReturnsSentencesInOrder() throws Exception {
		List<Map<String, Object>> rows = jdbc.queryForList("""
				select position, text_en, text_vi, duration_ms, audio_url from shadowing_sentence
				where lesson_id = ? order by position""", office1);
		int total = rows.stream().mapToInt(r -> ((Number) r.get("duration_ms")).intValue()).sum();
		mockMvc.perform(get(BASE + "/" + office1).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(office1.toString()))
			.andExpect(jsonPath("$.topic").value("OFFICE"))
			.andExpect(jsonPath("$.title").value("Daily Stand-up Meeting"))
			.andExpect(jsonPath("$.accent").value("en-US"))
			.andExpect(jsonPath("$.sentenceCount").value(rows.size()))
			.andExpect(jsonPath("$.durationMs").value(total))
			.andExpect(jsonPath("$.sentences.length()").value(rows.size()))
			.andExpect(jsonPath("$.sentences[*].position")
				.value(contains(rows.stream().map(r -> ((Number) r.get("position")).intValue()).toArray(Integer[]::new))))
			.andExpect(jsonPath("$.sentences[0].position").value(1))
			.andExpect(jsonPath("$.sentences[0].textEn").value(rows.get(0).get("text_en")))
			.andExpect(jsonPath("$.sentences[0].textVi").value(rows.get(0).get("text_vi")))
			.andExpect(jsonPath("$.sentences[0].durationMs").value(rows.get(0).get("duration_ms")))
			.andExpect(jsonPath("$.sentences[0].audioUrl").value("/audio/shadowing/office-1/01.mp3"))
			.andExpect(jsonPath("$.lastAttempt").value(nullValue()));
	}

	@Test
	void unknownLessonIs404() throws Exception {
		mockMvc.perform(get(BASE + "/" + UUID.randomUUID()).with(a.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(get(BASE + "/khong-phai-uuid").with(a.session())).andExpect(status().isNotFound());
		mockMvc.perform(a.json(post(BASE + "/" + UUID.randomUUID() + "/attempts"), scores("[1, 80, 80, 80]")))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void submitAveragesPractisedSentencesRoundingHalfUp() throws Exception {
		String body = mockMvc.perform(a.json(post(BASE + "/" + office1 + "/attempts"),
				scores("[1, 90, 70, 82]", "[3, 85, 75, 81]")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.lessonId").value(office1.toString()))
			// (90 + 85) / 2 = 87,5 ⇒ 88; (70 + 75) / 2 = 72,5 ⇒ 73; (82 + 81) / 2 = 81,5 ⇒ 82.
			.andExpect(jsonPath("$.pronunciationScore").value(88))
			.andExpect(jsonPath("$.speedScore").value(73))
			.andExpect(jsonPath("$.totalScore").value(82))
			.andExpect(jsonPath("$.sentencesPracticed").value(2))
			.andExpect(jsonPath("$.createdAt").isNotEmpty())
			.andReturn()
			.getResponse()
			.getContentAsString();
		UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
		Map<String, Object> row = jdbc.queryForMap("select * from shadowing_attempt where id = ?", id);
		assertThat(row).containsEntry("user_id", a.id())
			.containsEntry("lesson_id", office1)
			.containsEntry("pronunciation_score", 88)
			.containsEntry("speed_score", 73)
			.containsEntry("total_score", 82)
			.containsEntry("sentences_practiced", 2);
	}

	@Test
	void allSentencesOfTheLessonAreAccepted() throws Exception {
		String[] all = new String[office1Sentences];
		for (int i = 0; i < all.length; i++) {
			// Câu cuối 100 điểm, các câu khác 50 điểm, gửi theo thứ tự ngược.
			int score = i == 0 ? 100 : 50;
			all[i] = "[%d, %d, %d, %d]".formatted(office1Sentences - i, score, score, score);
		}
		int expected = (int) Math.round((100 + 50.0 * (office1Sentences - 1)) / office1Sentences);
		mockMvc.perform(a.json(post(BASE + "/" + office1 + "/attempts"), scores(all)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.totalScore").value(expected))
			.andExpect(jsonPath("$.sentencesPracticed").value(office1Sentences));
	}

	@Test
	void invalidScoresAre400AndSaveNothing() throws Exception {
		String url = BASE + "/" + office1 + "/attempts";
		expectInvalid(url, "{\"sentences\": []}", "sentences", "NotEmpty");
		expectInvalid(url, "{}", "sentences", "NotEmpty");
		expectInvalid(url, scores("[1, 101, 80, 80]"), "sentences[0].pronunciationScore", "Max");
		expectInvalid(url, scores("[1, 80, -1, 80]"), "sentences[0].speedScore", "Min");
		expectInvalid(url, scores("[1, 80, 80, 80]", "[2, 80, 80, null]"), "sentences[1].totalScore", "NotNull");
		expectInvalid(url, scores("[0, 80, 80, 80]"), "sentences[0].position", "Min");
		expectInvalid(url, "{\"sentences\": [null]}", "sentences[0]", "NotNull");
		expectInvalid(url, scores("[1, 80, 80, 80]", "[%d, 80, 80, 80]".formatted(office1Sentences + 1)),
				"sentences[1].position", "NotInLesson");
		expectInvalid(url, scores("[2, 80, 80, 80]", "[2, 70, 70, 70]"), "sentences[1].position", "Duplicate");
		String[] tooMany = new String[office1Sentences + 1];
		for (int i = 0; i < tooMany.length; i++) {
			tooMany[i] = "[%d, 80, 80, 80]".formatted(Math.min(i + 1, office1Sentences));
		}
		expectInvalid(url, scores(tooMany), "sentences", "Size");
		mockMvc.perform(a.json(post(url), "{\"sentences\": ")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		assertThat(jdbc.queryForObject("select count(*) from shadowing_attempt where user_id = ?", Integer.class,
				a.id())).isZero();
	}

	@Test
	void latestAttemptOfTheCallerShowsInListAndDetail() throws Exception {
		String url = BASE + "/" + office1 + "/attempts";
		mockMvc.perform(a.json(post(url), scores("[1, 60, 60, 60]"))).andExpect(status().isCreated());
		String second = mockMvc.perform(a.json(post(url), scores("[2, 90, 80, 86]")))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String secondId = JsonPath.read(second, "$.id");
		String createdAt = JsonPath.read(second, "$.createdAt");

		mockMvc.perform(get(BASE).param("topic", "OFFICE").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].lastAttempt.id").value(secondId))
			.andExpect(jsonPath("$.items[0].lastAttempt.totalScore").value(86))
			.andExpect(jsonPath("$.items[0].lastAttempt.pronunciationScore").value(90))
			.andExpect(jsonPath("$.items[0].lastAttempt.speedScore").value(80))
			.andExpect(jsonPath("$.items[0].lastAttempt.sentencesPracticed").value(1))
			.andExpect(jsonPath("$.items[0].lastAttempt.createdAt").value(createdAt))
			.andExpect(jsonPath("$.items[1].lastAttempt").value(nullValue()))
			.andExpect(jsonPath("$.items[2].lastAttempt").value(nullValue()));
		mockMvc.perform(get(BASE + "/" + office1).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.lastAttempt.id").value(secondId))
			.andExpect(jsonPath("$.lastAttempt.totalScore").value(86));
	}

	@Test
	void otherUsersAttemptsAreNeverShown() throws Exception {
		String body = mockMvc.perform(a.json(post(BASE + "/" + office1 + "/attempts"), scores("[1, 77, 66, 71]")))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String aAttempt = JsonPath.read(body, "$.id");

		for (ResultActions result : List.of(mockMvc.perform(get(BASE).with(b.session())),
				mockMvc.perform(get(BASE).param("topic", "OFFICE").with(b.session())),
				mockMvc.perform(get(BASE + "/" + office1).with(b.session())))) {
			String content = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
			assertThat(content).doesNotContain(aAttempt).doesNotContain(a.id().toString());
		}
		mockMvc.perform(get(BASE).with(b.session()))
			.andExpect(jsonPath("$.items[*].lastAttempt").value(everyItem(nullValue())));
		mockMvc.perform(get(BASE + "/" + office1).with(b.session()))
			.andExpect(jsonPath("$.lastAttempt").value(nullValue()));
		// A vẫn thấy lượt của mình.
		mockMvc.perform(get(BASE + "/" + office1).with(a.session()))
			.andExpect(jsonPath("$.lastAttempt.id").value(aAttempt));
	}

	@Test
	void requiresLoginAndCsrf() throws Exception {
		mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		mockMvc.perform(get(BASE + "/" + office1)).andExpect(status().isUnauthorized());
		mockMvc.perform(post(BASE + "/" + office1 + "/attempts").with(realCsrf(mockMvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content(scores("[1, 80, 80, 80]"))).andExpect(status().isUnauthorized());
		mockMvc.perform(post(BASE + "/" + office1 + "/attempts").with(a.session())
			.contentType(MediaType.APPLICATION_JSON)
			.content(scores("[1, 80, 80, 80]")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
		assertThat(jdbc.queryForObject("select count(*) from shadowing_attempt where user_id = ?", Integer.class,
				a.id())).isZero();
	}

	@Test
	void submittingRecordsTodayAsStudyDayWithoutChangingWordCounts() throws Exception {
		mockMvc.perform(a.json(post(BASE + "/" + office1 + "/attempts"), scores("[1, 80, 80, 80]")))
			.andExpect(status().isCreated());
		mockMvc.perform(a.json(post(BASE + "/" + office1 + "/attempts"), scores("[2, 70, 70, 70]")))
			.andExpect(status().isCreated());
		// PRD 4.10 (Q54): hoàn thành bài Shadowing là ngày học; tiến độ ngày (số từ đã ôn) không đổi.
		Map<String, Object> day = jdbc.queryForMap(
				"select count(*) as days, sum(words_reviewed) as reviewed, sum(words_added) as added"
						+ " from study_day where user_id = ?",
				a.id());
		assertThat(((Number) day.get("days")).intValue()).isEqualTo(1);
		assertThat(((Number) day.get("reviewed")).intValue()).isZero();
		assertThat(((Number) day.get("added")).intValue()).isZero();
		mockMvc.perform(get("/api/v1/auth/me").with(a.session())).andExpect(jsonPath("$.streak").value(1));
	}

	private void expectInvalid(String url, String body, String field, String code) throws Exception {
		mockMvc.perform(a.json(post(url), body))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors['" + field + "']").value(code));
	}

	/** Mỗi phần tử {@code "[position, pronunciation, speed, total]"} ⇒ body {@code {"sentences": [...]}}. */
	static String scores(String... sentences) {
		StringBuilder json = new StringBuilder("{\"sentences\": [");
		for (int i = 0; i < sentences.length; i++) {
			String[] v = sentences[i].replaceAll("[\\[\\]\\s]", "").split(",");
			json.append(i == 0 ? "" : ", ")
				.append("{\"position\": %s, \"pronunciationScore\": %s, \"speedScore\": %s, \"totalScore\": %s}"
					.formatted(v[0], v[1], v[2], v[3]));
		}
		return json.append("]}").toString();
	}

	static UUID lessonId(JdbcTemplate jdbc, String topic, int sortOrder) {
		return jdbc.queryForObject("select id from shadowing_lesson where topic = ? and sort_order = ?", UUID.class,
				topic, sortOrder);
	}

}
