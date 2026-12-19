package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;

import tools.jackson.databind.json.JsonMapper;

/**
 * API buổi học và phạm vi ôn {@code LESSON} (PRD 4.12, kiến trúc mục 4.5, 5.3a, 7.7, PLAN Task 59): danh sách kèm lộ
 * trình, chi tiết buổi (từ theo danh mục, cấu trúc kèm bài học, thì liên kết, buổi trước/sau), đổi trạng thái, xóa giữ
 * từ, phiên ôn chỉ gồm từ của buổi, cách ly A/B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LessonIT {

	private static final String BASE = "/api/v1/lessons";

	private static final JsonMapper JSON = JsonMapper.builder().build();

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

	@Test
	void emptyListStartsRoadmapAtSessionOne() throws Exception {
		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(0))
			.andExpect(jsonPath("$.counts.all").value(0))
			.andExpect(jsonPath("$.roadmap.current").value(nullValue()))
			.andExpect(jsonPath("$.roadmap.next").value(1))
			.andExpect(jsonPath("$.roadmap.total").value(90));
	}

	@Test
	void listShowsSessionsInOrderWithCountsAndRoadmap() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));
		importFile(a, session(1, "Giới thiệu bản thân", "name", "tên"));
		importFile(a, session(23, "Du lịch bụi & cắm trại", "tent", "cái lều"));
		mockMvc.perform(a.json(put(BASE + "/1/status"), "{\"status\": \"DONE\"}")).andExpect(status().isOk());
		mockMvc.perform(a.json(put(BASE + "/23/status"), "{\"status\": \"IN_PROGRESS\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("IN_PROGRESS"));

		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].session").value(org.hamcrest.Matchers.contains(1, 20, 23)))
			.andExpect(jsonPath("$.items[1].title").value("Máy tính & Internet · Bưu điện & gửi hàng"))
			.andExpect(jsonPath("$.items[1].studiedFrom").value("2026-11-26"))
			.andExpect(jsonPath("$.items[1].wordCount").value(45))
			.andExpect(jsonPath("$.items[1].grammarCount").value(1))
			.andExpect(jsonPath("$.items[1].dueCount").value(45))
			.andExpect(jsonPath("$.items[1].masteredPercent").value(0))
			.andExpect(jsonPath("$.counts.all").value(3))
			.andExpect(jsonPath("$.counts.notStarted").value(1))
			.andExpect(jsonPath("$.counts.inProgress").value(1))
			.andExpect(jsonPath("$.counts.done").value(1))
			.andExpect(jsonPath("$.roadmap.current").value(23))
			.andExpect(jsonPath("$.roadmap.currentTitle").value("Du lịch bụi & cắm trại"))
			.andExpect(jsonPath("$.roadmap.next").value(24))
			.andExpect(jsonPath("$.roadmap.done").value(1))
			.andExpect(jsonPath("$.roadmap.imported").value(3))
			// Học tiếp (Q63): buổi nhỏ nhất Đang học (23) đứng trước buổi Chưa học (20).
			.andExpect(jsonPath("$.roadmap.resume").value(23))
			.andExpect(jsonPath("$.roadmap.resumeTitle").value("Du lịch bụi & cắm trại"))
			.andExpect(jsonPath("$.items[1].practiceBestPercent").value(nullValue()))
			.andExpect(jsonPath("$.items[1].lastPracticedOn").value(nullValue()));

		mockMvc.perform(get(BASE).param("status", "DONE").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].session").value(1))
			.andExpect(jsonPath("$.counts.all").value(3));

		// Không còn buổi Đang học ⇒ Học tiếp là buổi nhỏ nhất Chưa học.
		mockMvc.perform(a.json(put(BASE + "/23/status"), "{\"status\": \"DONE\"}")).andExpect(status().isOk());
		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(jsonPath("$.roadmap.resume").value(20))
			.andExpect(jsonPath("$.roadmap.current").value(20));
	}

	@Test
	void detailGroupsWordsByCategoryAndIncludesFullGrammarAndTenses() throws Exception {
		importFile(a, session(1, "Giới thiệu bản thân", "name", "tên"));
		importFile(a, file("mistral-session20-v3-topics.json"));
		String withTense = """
				{"format": "vocasmart-import", "version": 1, "session": 20, "topics": [], "tenses": ["Past Simple"]}""";
		importFile(a, withTense);
		importFile(a, session(23, "Du lịch bụi & cắm trại", "tent", "cái lều"));

		mockMvc.perform(get(BASE + "/20").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.lessonId").value(notNullValue()))
			.andExpect(jsonPath("$.lesson.session").value(20))
			.andExpect(jsonPath("$.lesson.studiedTo").value("2026-11-27"))
			.andExpect(jsonPath("$.prevSession").value(1))
			.andExpect(jsonPath("$.nextSession").value(23))
			.andExpect(jsonPath("$.topics.length()").value(2))
			.andExpect(jsonPath("$.topics[0].categoryName").value("Máy tính & Internet"))
			.andExpect(jsonPath("$.topics[0].words.length()").value(22))
			.andExpect(jsonPath("$.topics[0].words[0].term").value("computer"))
			.andExpect(jsonPath("$.topics[1].categoryName").value("Bưu điện & gửi hàng"))
			.andExpect(jsonPath("$.topics[1].words.length()").value(23))
			.andExpect(jsonPath("$.grammar.length()").value(1))
			.andExpect(jsonPath("$.grammar[0].titleEn").value("Position of adverbs"))
			.andExpect(jsonPath("$.grammar[0].details").value(notNullValue()))
			.andExpect(jsonPath("$.tenses.length()").value(1))
			.andExpect(jsonPath("$.tenses[0].titleEn").value("Past Simple"))
			.andExpect(jsonPath("$.tenses[0].kind").value("TENSE"));
	}

	@Test
	void missingSessionIsNotFound() throws Exception {
		mockMvc.perform(get(BASE + "/5").with(a.session())).andExpect(status().isNotFound());
		mockMvc.perform(get(BASE + "/0").with(a.session())).andExpect(status().isBadRequest());
	}

	@Test
	void deletingLessonKeepsWordsAndGrammar() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));

		mockMvc.perform(delete(BASE + "/20").with(a.sessionWithCsrf())).andExpect(status().isNoContent());

		mockMvc.perform(get(BASE + "/20").with(a.session())).andExpect(status().isNotFound());
		assertThat(count("select count(*) from word where user_id = ? and lesson_id is null", a.id())).isEqualTo(45);
		assertThat(count("select count(*) from grammar_topic where owner_user_id = ?", a.id())).isEqualTo(1);
	}

	@Test
	void statusMustBeKnown() throws Exception {
		importFile(a, session(1, "Giới thiệu bản thân", "name", "tên"));
		mockMvc.perform(a.json(put(BASE + "/1/status"), "{\"status\": \"SKIPPED\"}"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(a.json(put(BASE + "/1/status"), "{}")).andExpect(status().isBadRequest());
	}

	// ---------------------------------------------------------------- phạm vi ôn LESSON

	@Test
	void lessonReviewContainsOnlyWordsOfThatLesson() throws Exception {
		importFile(a, session(1, "Giới thiệu bản thân", "name", "tên"));
		importFile(a, file("mistral-session20-v3-topics.json"));
		UUID lesson20 = jdbc.queryForObject("select id from lesson where user_id = ? and session_number = 20",
				UUID.class, a.id());

		String flashcard = body(mockMvc.perform(a.json(post("/api/v1/review-sessions"), """
				{"mode": "FLASHCARD", "scope": "LESSON", "lessonId": "%s"}""".formatted(lesson20)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.scope").value("LESSON"))
			.andExpect(jsonPath("$.lessonId").value(lesson20.toString()))
			.andExpect(jsonPath("$.lessonSession").value(20))
			.andExpect(jsonPath("$.total").value(45)));
		String sessionId = JsonPath.read(flashcard, "$.id");
		List<String> terms = JsonPath.read(flashcard, "$.items[*].term");
		assertThat(terms).hasSize(45).doesNotContain("name");
		// Q63: ôn theo buổi ⇒ buổi Chưa học thành Đang học; buổi khác giữ nguyên.
		assertThat(jdbc.queryForList("select session_number, status from lesson where user_id = ? order by 1",
				a.id()))
			.extracting(row -> row.get("status"))
			.containsExactly("NOT_STARTED", "IN_PROGRESS");

		mockMvc.perform(get("/api/v1/review-sessions/" + sessionId).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.lessonSession").value(20));

		mockMvc.perform(a.json(post("/api/v1/review-sessions"), """
				{"mode": "DAILY", "scope": "LESSON", "lessonId": "%s"}""".formatted(lesson20)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.total").value(45))
			.andExpect(jsonPath("$.items[*].term", everyItem(org.hamcrest.Matchers.not(is("name")))));
	}

	@Test
	void lessonScopeNeedsLessonAndAllowedMode() throws Exception {
		importFile(a, session(1, "Giới thiệu bản thân", "name", "tên"));
		UUID lesson = jdbc.queryForObject("select id from lesson where user_id = ?", UUID.class, a.id());

		mockMvc.perform(a.json(post("/api/v1/review-sessions"), "{\"mode\": \"FLASHCARD\", \"scope\": \"LESSON\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.lessonId").value("NotNull"));
		mockMvc.perform(a.json(post("/api/v1/review-sessions"), """
				{"mode": "RANDOM", "scope": "LESSON", "lessonId": "%s"}""".formatted(lesson)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.scope").value("InvalidForMode"));
	}

	// ---------------------------------------------------------------- cách ly A/B

	@Test
	void otherUsersLessonsAreInvisible() throws Exception {
		importFile(b, session(7, "Của B", "secret", "bí mật"));
		UUID bLesson = jdbc.queryForObject("select id from lesson where user_id = ?", UUID.class, b.id());

		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(0));
		mockMvc.perform(get(BASE + "/7").with(a.session())).andExpect(status().isNotFound());
		mockMvc.perform(a.json(put(BASE + "/7/status"), "{\"status\": \"DONE\"}")).andExpect(status().isNotFound());
		mockMvc.perform(delete(BASE + "/7").with(a.sessionWithCsrf())).andExpect(status().isNotFound());
		mockMvc.perform(a.json(post("/api/v1/review-sessions"), """
				{"mode": "FLASHCARD", "scope": "LESSON", "lessonId": "%s"}""".formatted(bLesson)))
			.andExpect(status().isNotFound());
		assertThat(jdbc.queryForObject("select status from lesson where id = ?", String.class, bLesson))
			.isEqualTo("NOT_STARTED");
	}

	// ---------------------------------------------------------------- helpers

	private void importFile(Account account, String content) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("content", content);
		body.put("options", Map.of());
		mockMvc.perform(account.json(post("/api/v1/imports"), JSON.writeValueAsString(body)))
			.andExpect(status().isCreated());
	}

	private static String session(int session, String topic, String term, String meaning) {
		return """
				{"format": "vocasmart-import", "version": 1, "session": %d,
				 "topics": [{"name": "%s", "words": [{"term": "%s", "meaning": "%s"}]}]}"""
			.formatted(session, topic, term, meaning);
	}

	private static String file(String name) throws IOException {
		try (InputStream in = LessonIT.class.getResourceAsStream("/import/" + name)) {
			assertThat(in).as(name).isNotNull();
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	private int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

}
