package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;
import com.vocasmart.vocabulary.WordService;

/** API từ vựng: CRUD, trùng từ, danh sách có trang và lọc, ngày học theo múi giờ, hạn mức, cách ly A/B. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, WordIT.ClockOverride.class })
class WordIT {

	/** 09:00 ngày 05/12/2026 ở Asia/Ho_Chi_Minh (UTC+7). */
	private static final Instant START = Instant.parse("2026-12-05T02:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	private Account a;

	private Account b;

	private UUID travel;

	@BeforeEach
	void setUp() throws Exception {
		clock.set(START);
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
		travel = category(a, "Du lịch");
	}

	@Test
	void createReturnsNewWordDueTodayInBoxZero() throws Exception {
		createWord(a, """
				{"categoryId": "%s", "term": "  airport ", "partOfSpeech": "NOUN", "meaning": " sân bay ",
				 "example": "  ", "exampleMeaning": ""}""".formatted(travel))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isString())
			.andExpect(jsonPath("$.categoryId").value(travel.toString()))
			.andExpect(jsonPath("$.categoryName").value("Du lịch"))
			.andExpect(jsonPath("$.term").value("airport"))
			.andExpect(jsonPath("$.partOfSpeech").value("NOUN"))
			.andExpect(jsonPath("$.meaning").value("sân bay"))
			.andExpect(jsonPath("$.example").doesNotExist())
			.andExpect(jsonPath("$.exampleMeaning").doesNotExist())
			.andExpect(jsonPath("$.box").value(0))
			.andExpect(jsonPath("$.mastered").value(false))
			.andExpect(jsonPath("$.dueToday").value(true))
			.andExpect(jsonPath("$.nextReviewAt").value("2026-12-05T02:00:00Z"));
	}

	@Test
	void duplicateTermInSameCategoryIsRejectedButAllowedElsewhere() throws Exception {
		word(a, travel, "Airport", "sân bay");
		createWord(a, wordJson(travel, "AIRPORT", "phi trường")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("WORD_DUPLICATED"));
		UUID office = category(a, "Công sở");
		createWord(a, wordJson(office, "airport", "sân bay")).andExpect(status().isCreated());
	}

	@Test
	void invalidInputReturnsFieldErrors() throws Exception {
		createWord(a, """
				{"term": " ", "meaning": "%s", "example": "%s"}""".formatted("m".repeat(201), "e".repeat(301)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.categoryId").value("NotNull"))
			.andExpect(jsonPath("$.errors.term").value("NotBlank"))
			.andExpect(jsonPath("$.errors.meaning").value("Size"))
			.andExpect(jsonPath("$.errors.example").value("Size"));
		createWord(a, """
				{"categoryId": "%s", "term": "go", "meaning": "đi", "partOfSpeech": "PRONOUN"}""".formatted(travel))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		mockMvc.perform(get("/api/v1/categories/" + travel + "/words").param("size", "51").with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.size").value("Max"));
	}

	@Test
	void addingWordRecordsStudyDayInUserTimezoneAroundMidnight() throws Exception {
		// 23:59:59 ngày 05/12 ở UTC+7.
		clock.set(Instant.parse("2026-12-05T16:59:59Z"));
		word(a, travel, "one", "một");
		// 00:00:00 ngày 06/12 ở UTC+7, vẫn là ngày 05/12 theo UTC.
		clock.set(Instant.parse("2026-12-05T17:00:00Z"));
		word(a, travel, "two", "hai");
		word(a, travel, "three", "ba");

		assertThat(studyDays(a)).containsExactly(Map.entry(LocalDate.parse("2026-12-05"), 1),
				Map.entry(LocalDate.parse("2026-12-06"), 2));
		assertThat(studyDays(b)).isEmpty();
	}

	@Test
	void listIsNewestFirstPagedAndFilteredIgnoringCaseAndAccents() throws Exception {
		for (int i = 1; i <= 11; i++) {
			word(a, travel, "word" + i, "nghĩa " + i);
			clock.advance(Duration.ofSeconds(1));
		}
		word(a, travel, "Coffee", "Cà phê");

		mockMvc.perform(get("/api/v1/categories/" + travel + "/words").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(10))
			.andExpect(jsonPath("$.items[0].term").value("Coffee"))
			.andExpect(jsonPath("$.items[1].term").value("word11"))
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(10))
			.andExpect(jsonPath("$.totalItems").value(12))
			.andExpect(jsonPath("$.totalPages").value(2));
		mockMvc.perform(get("/api/v1/categories/" + travel + "/words").param("page", "1").with(a.session()))
			.andExpect(jsonPath("$.items.length()").value(2))
			.andExpect(jsonPath("$.items[1].term").value("word1"));

		assertFilter("ca phe", "Coffee");
		assertFilter("COFF", "Coffee");
		assertFilter("word1", "word11", "word10", "word1");
		mockMvc.perform(get("/api/v1/categories/" + travel + "/words").param("q", "%").with(a.session()))
			.andExpect(jsonPath("$.totalItems").value(0));
	}

	/** Ký tự đặc biệt của LIKE ({@code _}, {@code %}) được tìm như chữ thường, không phải ký tự đại diện. */
	@Test
	void filterMatchesLikeSpecialCharactersLiterally() throws Exception {
		word(a, travel, "TEST_map", "bản đồ thử");
		clock.advance(Duration.ofSeconds(1));
		word(a, travel, "testXmap", "khác");
		clock.advance(Duration.ofSeconds(1));
		word(a, travel, "50% off", "giảm nửa giá");

		assertFilter("TEST_map", "TEST_map");
		assertFilter("t_m", "TEST_map");
		assertFilter("%", "50% off");
	}

	@Test
	void recentReturnsLatestWordsAcrossCategories() throws Exception {
		UUID office = category(a, "Công sở");
		word(a, travel, "airport", "sân bay");
		clock.advance(Duration.ofSeconds(1));
		word(a, office, "meeting", "cuộc họp");
		clock.advance(Duration.ofSeconds(1));
		word(a, travel, "hotel", "khách sạn");
		word(b, category(b, "Của B"), "secret", "bí mật");

		mockMvc.perform(get("/api/v1/words/recent").param("limit", "2").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].term").value("hotel"))
			.andExpect(jsonPath("$[0].categoryName").value("Du lịch"))
			.andExpect(jsonPath("$[1].term").value("meeting"))
			.andExpect(jsonPath("$[1].categoryName").value("Công sở"));
	}

	@Test
	void updateChangesContentAndCategoryButKeepsSchedule() throws Exception {
		UUID id = word(a, travel, "airport", "sân bay");
		word(a, travel, "hotel", "khách sạn");
		jdbc.update("update word set box = 3, next_review_at = '2026-12-12T02:00:00Z' where id = ?", id);
		UUID office = category(a, "Công sở");

		mockMvc.perform(a.json(put("/api/v1/words/" + id), """
				{"categoryId": "%s", "term": "Airport", "partOfSpeech": "NOUN", "meaning": "phi trường",
				 "example": "Meet me at the airport."}""".formatted(office)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.term").value("Airport"))
			.andExpect(jsonPath("$.categoryName").value("Công sở"))
			.andExpect(jsonPath("$.example").value("Meet me at the airport."))
			.andExpect(jsonPath("$.box").value(3))
			.andExpect(jsonPath("$.mastered").value(true))
			.andExpect(jsonPath("$.dueToday").value(false))
			.andExpect(jsonPath("$.nextReviewAt").value("2026-12-12T02:00:00Z"));

		UUID hotel2 = word(a, office, "hotel", "khách sạn");
		mockMvc.perform(a.json(put("/api/v1/words/" + hotel2), wordJson(office, "AIRPORT", "x")))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("WORD_DUPLICATED"));
	}

	@Test
	void deleteRemovesWord() throws Exception {
		UUID id = word(a, travel, "airport", "sân bay");
		mockMvc.perform(delete("/api/v1/words/" + id).with(a.sessionWithCsrf())).andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/words/" + id).with(a.session())).andExpect(status().isNotFound());
	}

	@Test
	void otherUsersWordsAndCategoriesAreNotFound() throws Exception {
		UUID id = word(a, travel, "airport", "sân bay");
		UUID bCategory = category(b, "Của B");

		mockMvc.perform(get("/api/v1/words/" + id).with(b.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(b.json(put("/api/v1/words/" + id), wordJson(bCategory, "stolen", "x")))
			.andExpect(status().isNotFound());
		mockMvc.perform(delete("/api/v1/words/" + id).with(b.sessionWithCsrf())).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/categories/" + travel + "/words").with(b.session()))
			.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/words/recent").with(b.session())).andExpect(jsonPath("$.length()").value(0));
		// Gắn từ vào danh mục của người khác.
		createWord(b, wordJson(travel, "intruder", "x")).andExpect(status().isNotFound());
		mockMvc.perform(a.json(put("/api/v1/words/" + id), wordJson(bCategory, "airport", "x")))
			.andExpect(status().isNotFound());

		assertThat(jdbc.queryForObject("select term from word where id = ?", String.class, id)).isEqualTo("airport");
		assertThat(jdbc.queryForObject("select count(*) from word where category_id = ?", Long.class, travel))
			.isEqualTo(1);
	}

	@Test
	void anonymousRequestIsUnauthenticated() throws Exception {
		mockMvc.perform(get("/api/v1/words/recent")).andExpect(status().isUnauthorized());
	}

	@Test
	void fiveThousandFirstWordIsRejectedWithLimit() throws Exception {
		jdbc.update("""
				insert into word (user_id, category_id, term, meaning_text, next_review_at)
				select ?, ?, 'w' || g, 'nghĩa', now() from generate_series(1, ?) g""", a.id(), travel,
				WordService.MAX_WORDS);
		createWord(a, wordJson(travel, "one-more", "thêm")).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("LIMIT_EXCEEDED"))
			.andExpect(jsonPath("$.limit").value(5000));
	}

	private void assertFilter(String q, String... terms) throws Exception {
		String body = mockMvc.perform(get("/api/v1/categories/" + travel + "/words").param("q", q).with(a.session()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		List<String> found = JsonPath.read(body, "$.items[*].term");
		assertThat(found).as("q=%s", q).containsExactly(terms);
	}

	private Map<LocalDate, Integer> studyDays(Account account) {
		Map<LocalDate, Integer> days = new java.util.LinkedHashMap<>();
		jdbc.query("select day, words_added from study_day where user_id = ? order by day",
				rs -> {
					days.put(rs.getObject("day", LocalDate.class), rs.getInt("words_added"));
				}, account.id());
		return days;
	}

	private ResultActions createWord(Account account, String body) throws Exception {
		return mockMvc.perform(account.json(post("/api/v1/words"), body));
	}

	private UUID word(Account account, UUID categoryId, String term, String meaning) throws Exception {
		String body = createWord(account, wordJson(categoryId, term, meaning)).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private static String wordJson(UUID categoryId, String term, String meaning) {
		return """
				{"categoryId": "%s", "term": "%s", "meaning": "%s"}""".formatted(categoryId, term, meaning);
	}

	private UUID category(Account account, String name) throws Exception {
		String body = mockMvc.perform(account.json(post("/api/v1/categories"), """
				{"name": "%s"}""".formatted(name)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class ClockOverride {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock(START);
		}

	}

}
