package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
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
 * API nhập bài học (PRD 4.11, kiến trúc mục 5.3a, PLAN Task 57): xem trước không ghi, nhập tạo danh mục theo chủ đề,
 * từ, cấu trúc, buổi học và liên kết thì; nhập lại không tạo bản sao và không đổi lịch ôn; hoàn tác chỉ xóa mục do lần
 * nhập tạo; cách ly A/B. Dùng file Mistral thật ở {@code src/test/resources/import/}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ImportIT {

	private static final String BASE = "/api/v1/imports";

	private static final String SESSION20 = "mistral-session20-v3-topics.json";

	private static final String DAY20_LEGACY = "mistral-day20-v2-fenced.json";

	private static final String PRESENT_SIMPLE = "00000000-0000-4000-a000-000000000001";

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

	// ---------------------------------------------------------------- xem trước

	@Test
	void previewValidatesWithoutWriting() throws Exception {
		preview(a, file(SESSION20), Map.of()).andExpect(status().isOk())
			.andExpect(jsonPath("$.fileValid").value(true))
			.andExpect(jsonPath("$.session").value(20))
			.andExpect(jsonPath("$.studiedFrom").value("2026-11-26"))
			.andExpect(jsonPath("$.studiedTo").value("2026-11-27"))
			.andExpect(jsonPath("$.alreadyImportedAt").value(nullValue()))
			.andExpect(jsonPath("$.lessonExists").value(false))
			.andExpect(jsonPath("$.topics.length()").value(2))
			.andExpect(jsonPath("$.topics[0].name").value("Máy tính & Internet"))
			.andExpect(jsonPath("$.topics[0].categoryId").value(nullValue()))
			.andExpect(jsonPath("$.topics[0].words.length()").value(22))
			.andExpect(jsonPath("$.topics[1].words.length()").value(23))
			.andExpect(jsonPath("$.topics[*].words[*].status", everyItem(is("NEW"))))
			.andExpect(jsonPath("$.grammar[0].status").value("ERROR"))
			.andExpect(jsonPath("$.grammar[0].issues[0].code").value("TOO_LONG"))
			.andExpect(jsonPath("$.grammar[1].status").value("NEW"))
			.andExpect(jsonPath("$.summary.importable").value(46))
			.andExpect(jsonPath("$.summary.newCategories").value(2))
			.andExpect(jsonPath("$.summary.errorRows").value(1));

		assertThat(count("select count(*) from word where user_id = ?", a.id())).isZero();
		assertThat(count("select count(*) from category where user_id = ?", a.id())).isZero();
		assertThat(count("select count(*) from lesson where user_id = ?", a.id())).isZero();
	}

	@Test
	void previewOfGarbageOrWrongVersionIsFileInvalid() throws Exception {
		preview(a, "Xin lỗi, tôi không xuất được.", Map.of()).andExpect(status().isOk())
			.andExpect(jsonPath("$.fileValid").value(false))
			.andExpect(jsonPath("$.fileIssues[0].code").value("NOT_JSON"));
		preview(a, "{\"format\": \"vocasmart-import\", \"version\": 2, \"session\": 1, \"topics\": []}", Map.of())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.fileValid").value(false))
			.andExpect(jsonPath("$.fileIssues[0].code").value("VERSION_UNSUPPORTED"));
	}

	@Test
	void commitOfInvalidFileIsRejected() throws Exception {
		commit(a, "{\"format\": \"khác\", \"version\": 1, \"session\": 1}", Map.of()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("IMPORT_INVALID"))
			.andExpect(jsonPath("$.issues[0].code").value("FORMAT_INVALID"));
	}

	@Test
	void contentOverLimitIsRejected() throws Exception {
		commit(a, "x".repeat(512 * 1024 + 1), Map.of()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.content").value("Size"));
	}

	// ---------------------------------------------------------------- nhập

	@Test
	void commitCreatesCategoryPerTopicWordsRuleAndLesson() throws Exception {
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.importId").value(notNullValue()))
			.andExpect(jsonPath("$.session").value(20))
			.andExpect(jsonPath("$.wordsCreated").value(45))
			.andExpect(jsonPath("$.wordsUpdated").value(0))
			.andExpect(jsonPath("$.grammarCreated").value(1))
			.andExpect(jsonPath("$.skipped").value(1));

		assertThat(jdbc.queryForList("select name from category where user_id = ? order by name", String.class,
				a.id()))
			.containsExactly("Bưu điện & gửi hàng", "Máy tính & Internet");
		Map<String, Object> lesson = jdbc.queryForMap(
				"select id, title, studied_from::text as f, studied_to::text as t, status from lesson where user_id = ?",
				a.id());
		assertThat(lesson.get("title")).isEqualTo("Máy tính & Internet · Bưu điện & gửi hàng");
		assertThat(lesson.get("f")).isEqualTo("2026-11-26");
		assertThat(lesson.get("t")).isEqualTo("2026-11-27");
		assertThat(lesson.get("status")).isEqualTo("NOT_STARTED");
		assertThat(count("select count(*) from word where user_id = ? and lesson_id = ? and import_batch_id is not null",
				a.id(), lesson.get("id")))
			.isEqualTo(45);
		assertThat(jdbc.queryForObject("""
				select details from grammar_topic where owner_user_id = ? and lesson_id = ?""", String.class, a.id(),
				lesson.get("id")))
			.startsWith("## Vị trí giữa câu: still / already / just / always");
		assertThat(jdbc.queryForObject("""
				select words_added from study_day where user_id = ?""", Integer.class, a.id()))
			.isEqualTo(45);
		assertThat(count("select count(*) from word where user_id = ? and box = 0", a.id())).isEqualTo(45);
	}

	@Test
	void reimportIsDuplicateAndKeepsSchedule() throws Exception {
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated());
		jdbc.update("update word set box = 2, next_review_at = timestamptz '2030-01-01T00:00:00Z' where user_id = ?",
				a.id());

		preview(a, file(SESSION20), Map.of()).andExpect(status().isOk())
			.andExpect(jsonPath("$.alreadyImportedAt").value(notNullValue()))
			.andExpect(jsonPath("$.lessonExists").value(true))
			.andExpect(jsonPath("$.topics[0].categoryId").value(notNullValue()))
			.andExpect(jsonPath("$.topics[*].words[*].status", everyItem(is("DUPLICATE"))))
			.andExpect(jsonPath("$.grammar[1].status").value("DUPLICATE"))
			.andExpect(jsonPath("$.summary.importable").value(0))
			.andExpect(jsonPath("$.summary.newCategories").value(0));
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.wordsCreated").value(0))
			.andExpect(jsonPath("$.grammarCreated").value(0));

		assertThat(count("select count(*) from word where user_id = ?", a.id())).isEqualTo(45);
		assertThat(count("select count(*) from lesson where user_id = ?", a.id())).isEqualTo(1);
		assertThat(count("select count(*) from category where user_id = ?", a.id())).isEqualTo(2);
		assertThat(count("select count(*) from word where user_id = ? and box = 2 and next_review_at = "
				+ "timestamptz '2030-01-01T00:00:00Z'", a.id()))
			.isEqualTo(45);
	}

	@Test
	void updateExistingChangesMeaningButNotSchedule() throws Exception {
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated());
		jdbc.update("""
				update word set meaning_text = 'nghĩa cũ', box = 3,
				                next_review_at = timestamptz '2030-01-01T00:00:00Z'
				where user_id = ? and term = 'computer'""", a.id());

		commit(a, file(SESSION20), Map.of("updateExistingWords", true)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.wordsCreated").value(0))
			.andExpect(jsonPath("$.wordsUpdated").value(45));

		Map<String, Object> word = jdbc.queryForMap("""
				select meaning_text, box, next_review_at = timestamptz '2030-01-01T00:00:00Z' as same_schedule
				from word where user_id = ? and term = 'computer'""", a.id());
		assertThat(word.get("meaning_text")).isEqualTo("máy tính");
		assertThat(((Number) word.get("box")).intValue()).isEqualTo(3);
		assertThat(word.get("same_schedule")).isEqualTo(true);
	}

	@Test
	void topicCanGoIntoAnExistingCategory() throws Exception {
		String tech = createCategory(a, "Công nghệ");

		preview(a, file(SESSION20), Map.of("topicCategories", Map.of("Máy tính & Internet", tech)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.topics[0].categoryId").value(tech))
			.andExpect(jsonPath("$.topics[0].categoryName").value("Công nghệ"))
			.andExpect(jsonPath("$.summary.newCategories").value(1));
		commit(a, file(SESSION20), Map.of("topicCategories", Map.of("Máy tính & Internet", tech)))
			.andExpect(status().isCreated());

		assertThat(count("select count(*) from word where user_id = ? and category_id = ?", a.id(),
				UUID.fromString(tech)))
			.isEqualTo(22);
		assertThat(count("select count(*) from category where user_id = ? and name = 'Máy tính & Internet'", a.id()))
			.isZero();
	}

	@Test
	void existingCategoryWithSameNameIsReused() throws Exception {
		String mail = createCategory(a, "bưu điện & GỬI HÀNG");

		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated());

		assertThat(count("select count(*) from word where user_id = ? and category_id = ?", a.id(),
				UUID.fromString(mail)))
			.isEqualTo(23);
		assertThat(count("select count(*) from category where user_id = ?", a.id())).isEqualTo(2);
	}

	@Test
	void tensesAreLinkedAndSystemTenseRuleIsNotCopied() throws Exception {
		String content = """
				{"format": "vocasmart-import", "version": 1, "session": 1,
				 "topics": [{"name": "Giới thiệu bản thân", "words": [
				   {"term": "introduce", "partOfSpeech": "v.", "meaning": "giới thiệu (bản thân)"}]}],
				 "tenses": ["Present Simple"],
				 "grammar": [{"title": "Hiện tại đơn (Present Simple)", "formula": "S + V(s/es)",
				              "description": "Thói quen", "example": "I work.\\n(Tôi làm việc.)"}]}""";

		commit(a, content, Map.of()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.wordsCreated").value(1))
			.andExpect(jsonPath("$.grammarCreated").value(0))
			.andExpect(jsonPath("$.tensesLinked").value(1));

		assertThat(count("""
				select count(*) from lesson_tense lt join lesson l on l.id = lt.lesson_id
				where l.user_id = ? and lt.topic_id = ?""", a.id(), UUID.fromString(PRESENT_SIMPLE)))
			.isEqualTo(1);
		assertThat(count("select count(*) from grammar_topic where owner_user_id = ?", a.id())).isZero();
		Map<String, Object> word = jdbc.queryForMap(
				"select meaning_text, part_of_speech from word where user_id = ? and term = 'introduce'", a.id());
		assertThat(word.get("meaning_text")).isEqualTo("giới thiệu");
		assertThat(word.get("part_of_speech")).isEqualTo("VERB");
	}

	@Test
	void legacyFencedFileImportsAsOneTopic() throws Exception {
		commit(a, file(DAY20_LEGACY), Map.of()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.session").value(20))
			.andExpect(jsonPath("$.wordsCreated").value(44))
			.andExpect(jsonPath("$.grammarCreated").value(2));

		assertThat(jdbc.queryForList("select name from category where user_id = ?", String.class, a.id()))
			.containsExactly("Ngày 20 - Máy tính & Internet, Bưu điện & gửi hàng");
	}

	@Test
	void secondPartOfSameSessionMergesIntoLesson() throws Exception {
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated());
		String part2 = """
				{"format": "vocasmart-import", "version": 1, "session": 20, "studiedTo": "2026-11-28", "topics": [],
				 "grammar": [{"title": "Động từ sai khiến (Causative Verbs)", "formula": "make + O + V",
				              "description": "Mô tả", "example": "She made me sign.\\n(Cô ấy bắt tôi ký.)",
				              "details": "> She made me sign.\\n= Cô ấy bắt tôi ký."}]}""";

		commit(a, part2, Map.of()).andExpect(status().isCreated()).andExpect(jsonPath("$.grammarCreated").value(1));

		Map<String, Object> lesson = jdbc.queryForMap(
				"select id, title, studied_to::text as t from lesson where user_id = ?", a.id());
		assertThat(lesson.get("title")).isEqualTo("Máy tính & Internet · Bưu điện & gửi hàng");
		assertThat(lesson.get("t")).isEqualTo("2026-11-28");
		assertThat(count("select count(*) from grammar_topic where owner_user_id = ? and lesson_id = ?", a.id(),
				lesson.get("id")))
			.isEqualTo(2);
	}

	// ---------------------------------------------------------------- lịch sử và hoàn tác

	@Test
	void historyListsOwnImportsNewestFirst() throws Exception {
		commit(a, file(DAY20_LEGACY), Map.of()).andExpect(status().isCreated());
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated());
		commit(b, file(SESSION20), Map.of()).andExpect(status().isCreated());

		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalItems").value(2))
			.andExpect(jsonPath("$.items[0].session").value(20))
			.andExpect(jsonPath("$.items[0].source").value("mistral"))
			.andExpect(jsonPath("$.items[1].wordsCreated").value(44));
	}

	@Test
	void undoDeletesOnlyWhatTheImportCreated() throws Exception {
		String mail = createCategory(a, "Bưu điện & gửi hàng");
		mockMvc.perform(a.json(post("/api/v1/words"), """
				{"categoryId": "%s", "term": "postcard", "meaning": "bưu thiếp"}""".formatted(mail)))
			.andExpect(status().isCreated());
		String importId = id(commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated()), "$.importId");

		mockMvc.perform(delete(BASE + "/" + importId).with(a.sessionWithCsrf()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.deletedWords").value(45))
			.andExpect(jsonPath("$.deletedGrammar").value(1))
			.andExpect(jsonPath("$.lessonDeleted").value(true));

		assertThat(jdbc.queryForList("select term from word where user_id = ?", String.class, a.id()))
			.containsExactly("postcard");
		assertThat(count("select count(*) from lesson where user_id = ?", a.id())).isZero();
		assertThat(count("select count(*) from import_batch where user_id = ?", a.id())).isZero();
		assertThat(count("select count(*) from grammar_topic where owner_user_id = ?", a.id())).isZero();
	}

	@Test
	void undoKeepsLessonWhenAnotherImportStillHasContent() throws Exception {
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated());
		String part2 = """
				{"format": "vocasmart-import", "version": 1, "session": 20, "topics": [],
				 "grammar": [{"title": "Động từ sai khiến (Causative Verbs)", "formula": "make + O + V",
				              "description": "Mô tả", "example": "Ví dụ", "details": "> A.\\n= B."}]}""";
		String second = id(commit(a, part2, Map.of()).andExpect(status().isCreated()), "$.importId");

		mockMvc.perform(delete(BASE + "/" + second).with(a.sessionWithCsrf()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.deletedWords").value(0))
			.andExpect(jsonPath("$.deletedGrammar").value(1))
			.andExpect(jsonPath("$.lessonDeleted").value(false));
		assertThat(count("select count(*) from word where user_id = ? and lesson_id is not null", a.id()))
			.isEqualTo(45);
	}

	// ---------------------------------------------------------------- cách ly A/B

	@Test
	void otherUsersImportCannotBeUndone() throws Exception {
		String importId = id(commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated()), "$.importId");

		mockMvc.perform(delete(BASE + "/" + importId).with(b.sessionWithCsrf())).andExpect(status().isNotFound());
		assertThat(count("select count(*) from word where user_id = ?", a.id())).isEqualTo(45);
	}

	@Test
	void otherUsersCategoryCannotBeTarget() throws Exception {
		String foreign = createCategory(a, "Của A");

		preview(b, file(SESSION20), Map.of("topicCategories", Map.of("Máy tính & Internet", foreign)))
			.andExpect(status().isNotFound());
		commit(b, file(SESSION20), Map.of("topicCategories", Map.of("Máy tính & Internet", foreign)))
			.andExpect(status().isNotFound());
		assertThat(count("select count(*) from word where user_id = ?", b.id())).isZero();
	}

	@Test
	void duplicatesAreJudgedPerUser() throws Exception {
		commit(a, file(SESSION20), Map.of()).andExpect(status().isCreated());

		preview(b, file(SESSION20), Map.of()).andExpect(status().isOk())
			.andExpect(jsonPath("$.alreadyImportedAt").value(nullValue()))
			.andExpect(jsonPath("$.lessonExists").value(false))
			.andExpect(jsonPath("$.topics[*].words[*].status", everyItem(is("NEW"))));
	}

	@Test
	void requiresLoginAndCsrf() throws Exception {
		mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());
		mockMvc.perform(post(BASE).with(a.session())
			.contentType("application/json")
			.content(body(file(SESSION20), Map.of()))).andExpect(status().isForbidden());
	}

	// ---------------------------------------------------------------- helpers

	private ResultActions preview(Account account, String content, Map<String, Object> options) throws Exception {
		return mockMvc.perform(account.json(post(BASE + "/preview"), body(content, options)));
	}

	private ResultActions commit(Account account, String content, Map<String, Object> options) throws Exception {
		return mockMvc.perform(account.json(post(BASE), body(content, options)));
	}

	private static String body(String content, Map<String, Object> options) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("content", content);
		body.put("options", options);
		return JSON.writeValueAsString(body);
	}

	private static String file(String name) throws IOException {
		try (InputStream in = ImportIT.class.getResourceAsStream("/import/" + name)) {
			assertThat(in).as(name).isNotNull();
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private String createCategory(Account account, String name) throws Exception {
		return id(mockMvc.perform(account.json(post("/api/v1/categories"), JSON.writeValueAsString(Map.of("name", name))))
			.andExpect(status().isCreated()), "$.id");
	}

	private static String id(ResultActions result, String path) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
	}

	private int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

}
