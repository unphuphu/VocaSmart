package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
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

/**
 * API phiên ôn tập: chọn từ theo từng chế độ (kiến trúc 7.7), "đến hạn hôm nay" quanh nửa đêm theo múi giờ người dùng,
 * ẩn nghĩa ở chế độ gõ nghĩa, phạm vi rỗng, một phiên đang làm, cách ly A/B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, ReviewSessionIT.ClockOverride.class })
class ReviewSessionIT {

	/** 09:00 ngày 05/12/2026 ở Asia/Ho_Chi_Minh (UTC+7). */
	private static final Instant START = Instant.parse("2026-12-05T02:00:00Z");

	/** 00:00 ngày 06/12/2026 giờ Việt Nam. */
	private static final Instant LOCAL_MIDNIGHT = Instant.parse("2026-12-05T17:00:00Z");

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
	void flashcardTakesWordsDueBeforeLocalMidnightOldestFirstWithMeaning() throws Exception {
		word(a, travel, "airport", "sân bay", "The airport is busy.", "Sân bay đông đúc.");
		UUID late = word(a, travel, "late", "muộn", null, null);
		UUID tomorrow = word(a, travel, "tomorrow", "ngày mai", null, null);
		setNextReview(late, LOCAL_MIDNIGHT.minusSeconds(1));
		setNextReview(tomorrow, LOCAL_MIDNIGHT);

		createSession(a, "FLASHCARD", "DUE_TODAY", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").isString())
			.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
			.andExpect(jsonPath("$.total").value(2))
			.andExpect(jsonPath("$.answered").value(0))
			.andExpect(jsonPath("$.position").value(1))
			.andExpect(jsonPath("$.items[*].term", contains("airport", "late")))
			.andExpect(jsonPath("$.current.term").value("airport"))
			.andExpect(jsonPath("$.current.categoryName").value("Du lịch"))
			.andExpect(jsonPath("$.current.meaning").value("sân bay"))
			.andExpect(jsonPath("$.current.example").value("The airport is busy."))
			.andExpect(jsonPath("$.current.exampleMeaning").value("Sân bay đông đúc."))
			.andExpect(jsonPath("$.upcoming", contains("late")))
			.andExpect(jsonPath("$.stats.answered").value(0))
			.andExpect(jsonPath("$.stats.percentCorrect").value(0));

		// Đúng nửa đêm giờ Việt Nam: từ hẹn 00:00 ngày 06/12 đã đến hạn.
		clock.set(LOCAL_MIDNIGHT);
		mockMvc.perform(get("/api/v1/review-sessions/scopes").param("mode", "FLASHCARD").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].scope").value("DUE_TODAY"))
			.andExpect(jsonPath("$[0].categoryId").doesNotExist())
			.andExpect(jsonPath("$[0].count").value(3))
			.andExpect(jsonPath("$[1].categoryName").value("Du lịch"))
			.andExpect(jsonPath("$[1].count").value(3));
	}

	@Test
	void flashcardCanFilterByCategory() throws Exception {
		UUID office = category(a, "Công sở");
		word(a, travel, "airport", "sân bay", null, null);
		word(a, office, "meeting", "cuộc họp", null, null);

		createSession(a, "FLASHCARD", "DUE_TODAY", office).andExpect(status().isOk())
			.andExpect(jsonPath("$.categoryId").value(office.toString()))
			.andExpect(jsonPath("$.categoryName").value("Công sở"))
			.andExpect(jsonPath("$.items[*].term", contains("meeting")));
	}

	@Test
	void typedModeNeverReturnsMeaningBeforeAnswer() throws Exception {
		word(a, travel, "airport", "sân bay", "The airport is busy.", "Sân bay đông đúc.");

		String body = createSession(a, "DAILY", "DUE_TODAY", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.current.term").value("airport"))
			.andExpect(jsonPath("$.current.example").value("The airport is busy."))
			.andExpect(jsonPath("$.current.meaning").doesNotExist())
			.andExpect(jsonPath("$.current.exampleMeaning").doesNotExist())
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(body).doesNotContain("sân bay").doesNotContain("Sân bay đông đúc");
		String id = JsonPath.read(body, "$.id");

		for (String path : List.of("/api/v1/review-sessions/" + id, "/api/v1/review-sessions/active")) {
			String again = mockMvc.perform(get(path).with(a.session()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.current.meaning").doesNotExist())
				.andReturn()
				.getResponse()
				.getContentAsString();
			assertThat(again).doesNotContain("sân bay");
		}
	}

	@Test
	void dailyLearnedTodayTakesWordsAddedOrReviewedSinceLocalMidnight() throws Exception {
		UUID old = word(a, travel, "old", "cũ", null, null);
		UUID reviewed = word(a, travel, "reviewed", "đã ôn", null, null);
		word(a, travel, "fresh", "mới", null, null);
		// 23:59:59 ngày 04/12 giờ Việt Nam là "hôm qua".
		Instant yesterday = Instant.parse("2026-12-04T16:59:59Z");
		jdbc.update("update word set created_at = ? where id in (?, ?)", Timestamp.from(yesterday), old, reviewed);
		jdbc.update("update word set last_reviewed_at = ? where id = ?",
				Timestamp.from(Instant.parse("2026-12-04T17:00:00Z")), reviewed);
		jdbc.update("update word set last_reviewed_at = ? where id = ?", Timestamp.from(yesterday), old);

		createSession(a, "DAILY", "LEARNED_TODAY", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.total").value(2))
			.andExpect(jsonPath("$.items[?(@.term == 'old')]").isEmpty());
		mockMvc.perform(get("/api/v1/review-sessions/scopes").param("mode", "DAILY").with(a.session()))
			.andExpect(jsonPath("$[0].scope").value("LEARNED_TODAY"))
			.andExpect(jsonPath("$[0].count").value(2))
			.andExpect(jsonPath("$[1].scope").value("DUE_TODAY"))
			.andExpect(jsonPath("$[1].count").value(3));
	}

	@Test
	void weeklyTakesWordsAddedOrAnsweredWrongInLastSevenDays() throws Exception {
		UUID edge = word(a, travel, "edge", "biên", null, null);
		UUID tooOld = word(a, travel, "tooold", "quá cũ", null, null);
		UUID wrong = word(a, travel, "wrong", "sai", null, null);
		word(a, travel, "fresh", "mới", null, null);
		// Tuần = 29/11 → 05/12 giờ Việt Nam; 00:00 ngày 29/11 là 17:00Z ngày 28/11.
		jdbc.update("update word set created_at = ? where id = ?", Timestamp.from(Instant.parse("2026-11-28T17:00:00Z")),
				edge);
		jdbc.update("update word set created_at = ? where id in (?, ?)",
				Timestamp.from(Instant.parse("2026-11-28T16:59:59Z")), tooOld, wrong);
		// "wrong" bị trả lời sai hôm nay trong một phiên trước đó.
		String session = id(createSession(a, "CATEGORY", "CATEGORY", travel));
		jdbc.update("update review_session_item set is_correct = false, answered_at = ? where session_id = ? and word_id = ?",
				Timestamp.from(START), UUID.fromString(session), wrong);

		createSession(a, "WEEKLY", "ALL", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.total").value(3))
			.andExpect(jsonPath("$.items[?(@.term == 'tooold')]").isEmpty())
			.andExpect(jsonPath("$.items[?(@.term == 'wrong')]").isNotEmpty())
			.andExpect(jsonPath("$.items[?(@.term == 'edge')]").isNotEmpty());
	}

	@Test
	void randomTakesTenAndSessionsAreCappedAtFifty() throws Exception {
		bulkWords(a, travel, 55);

		createSession(a, "RANDOM", "ALL", null).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(10));
		createSession(a, "CATEGORY", "CATEGORY", travel).andExpect(status().isOk())
			.andExpect(jsonPath("$.total").value(50))
			.andExpect(jsonPath("$.upcoming.length()").value(3));
		mockMvc.perform(get("/api/v1/review-sessions/scopes").param("mode", "RANDOM").with(a.session()))
			.andExpect(jsonPath("$[0].count").value(10));
		mockMvc.perform(get("/api/v1/review-sessions/scopes").param("mode", "CATEGORY").with(a.session()))
			.andExpect(jsonPath("$[0].scope").value("CATEGORY"))
			.andExpect(jsonPath("$[0].categoryId").value(travel.toString()))
			.andExpect(jsonPath("$[0].count").value(50));
	}

	@Test
	void categoryModeTakesOnlyThatCategory() throws Exception {
		UUID office = category(a, "Công sở");
		word(a, travel, "airport", "sân bay", null, null);
		word(a, office, "meeting", "cuộc họp", null, null);
		setNextReview(word(a, office, "desk", "bàn", null, null), LOCAL_MIDNIGHT.plusSeconds(86_400 * 10));

		createSession(a, "CATEGORY", "CATEGORY", office).andExpect(status().isOk())
			.andExpect(jsonPath("$.total").value(2))
			.andExpect(jsonPath("$.items[?(@.term == 'airport')]").isEmpty());
	}

	@Test
	void invalidModeAndScopeCombinationsAreRejected() throws Exception {
		createSession(a, "FLASHCARD", "ALL", null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.scope").value("InvalidForMode"));
		createSession(a, "CATEGORY", "CATEGORY", null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.categoryId").value("NotNull"));
		mockMvc.perform(a.json(post("/api/v1/review-sessions"), "{\"scope\": \"ALL\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.mode").value("NotNull"));
		mockMvc.perform(get("/api/v1/review-sessions/scopes").param("mode", "SOMETHING").with(a.session()))
			.andExpect(status().isBadRequest());
	}

	@Test
	void emptyScopeReturnsNoItemsAndKeepsCurrentSession() throws Exception {
		createSession(a, "DAILY", "DUE_TODAY", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").doesNotExist())
			.andExpect(jsonPath("$.total").value(0))
			.andExpect(jsonPath("$.items").isEmpty())
			.andExpect(jsonPath("$.current").doesNotExist());
		mockMvc.perform(get("/api/v1/review-sessions/active").with(a.session())).andExpect(status().isNoContent());

		word(a, travel, "airport", "sân bay", null, null);
		String running = id(createSession(a, "CATEGORY", "CATEGORY", travel));
		createSession(a, "WEEKLY", "ALL", null).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
		String weekly = activeId(a);
		assertThat(weekly).isNotEqualTo(running);
		// Phạm vi rỗng không bỏ dở phiên đang làm.
		UUID empty = category(a, "Trống");
		createSession(a, "CATEGORY", "CATEGORY", empty).andExpect(jsonPath("$.items").isEmpty());
		assertThat(activeId(a)).isEqualTo(weekly);
	}

	@Test
	void newSessionAbandonsThePreviousOne() throws Exception {
		word(a, travel, "airport", "sân bay", null, null);
		String first = id(createSession(a, "FLASHCARD", "DUE_TODAY", null));
		String second = id(createSession(a, "DAILY", "DUE_TODAY", null));

		mockMvc.perform(get("/api/v1/review-sessions/" + first).with(a.session()))
			.andExpect(jsonPath("$.status").value("ABANDONED"));
		assertThat(activeId(a)).isEqualTo(second);
		assertThat(jdbc.queryForObject(
				"select count(*) from review_session where user_id = ? and status = 'IN_PROGRESS'", Integer.class,
				a.id()))
			.isEqualTo(1);
	}

	@Test
	void usersCannotSeeOrUseEachOthersSessionsAndCategories() throws Exception {
		word(a, travel, "airport", "sân bay", null, null);
		String session = id(createSession(a, "FLASHCARD", "DUE_TODAY", null));

		mockMvc.perform(get("/api/v1/review-sessions/" + session).with(b.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(get("/api/v1/review-sessions/active").with(b.session())).andExpect(status().isNoContent());
		createSession(b, "CATEGORY", "CATEGORY", travel).andExpect(status().isNotFound());
		createSession(b, "FLASHCARD", "DUE_TODAY", travel).andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/review-sessions/scopes").param("mode", "CATEGORY").with(b.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").isEmpty());
		mockMvc.perform(get("/api/v1/review-sessions/scopes").param("mode", "FLASHCARD").with(b.session()))
			.andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].count").value(0));
		// B tạo phiên của mình không làm phiên của A bị bỏ dở.
		word(b, category(b, "Riêng"), "secret", "bí mật", null, null);
		createSession(b, "FLASHCARD", "DUE_TODAY", null).andExpect(jsonPath("$.items[*].term", contains("secret")));
		assertThat(activeId(a)).isEqualTo(session);
		mockMvc.perform(get("/api/v1/review-sessions/active")).andExpect(status().isUnauthorized());
	}

	private ResultActions createSession(Account account, String mode, String scope, UUID categoryId)
			throws Exception {
		String category = categoryId == null ? "null" : "\"" + categoryId + "\"";
		return mockMvc.perform(account.json(post("/api/v1/review-sessions"), """
				{"mode": "%s", "scope": "%s", "categoryId": %s}""".formatted(mode, scope, category)));
	}

	private static String id(ResultActions result) throws Exception {
		return JsonPath.read(result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	private String activeId(Account account) throws Exception {
		return id(mockMvc.perform(get("/api/v1/review-sessions/active").with(account.session())));
	}

	private void setNextReview(UUID wordId, Instant at) {
		jdbc.update("update word set next_review_at = ? where id = ?", Timestamp.from(at), wordId);
	}

	private void bulkWords(Account account, UUID categoryId, int count) {
		jdbc.update("""
				insert into word (user_id, category_id, term, meaning_text, next_review_at)
				select ?, ?, 'word' || g, 'nghĩa ' || g, ? from generate_series(1, ?) g""", account.id(), categoryId,
				Timestamp.from(START), count);
	}

	private UUID word(Account account, UUID categoryId, String term, String meaning, String example,
			String exampleMeaning) throws Exception {
		String body = mockMvc.perform(account.json(post("/api/v1/words"), """
				{"categoryId": "%s", "term": "%s", "meaning": "%s", "example": %s, "exampleMeaning": %s}"""
			.formatted(categoryId, term, meaning, quote(example), quote(exampleMeaning))))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private static String quote(String value) {
		return value == null ? "null" : "\"" + value + "\"";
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

	@TestConfiguration
	static class ClockOverride {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock(START);
		}

	}

}
