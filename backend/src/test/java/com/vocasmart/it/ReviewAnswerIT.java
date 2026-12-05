package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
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

/**
 * Trả lời câu ôn: chấm gõ nghĩa và Flashcard, hộp Leitner, lịch ôn, ngày học (mỗi từ một lần mỗi ngày), chỉ nhận item
 * hiện tại, tổng hợp, ôn lại từ sai, từ bị xóa giữa phiên, cách ly A/B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, ReviewAnswerIT.ClockOverride.class })
class ReviewAnswerIT {

	/** 09:00 ngày 05/12/2026 ở Asia/Ho_Chi_Minh (UTC+7). */
	private static final Instant START = Instant.parse("2026-12-05T02:00:00Z");

	/** 00:00 ngày 05/12/2026 giờ Việt Nam. */
	private static final Instant TODAY_LOCAL = Instant.parse("2026-12-04T17:00:00Z");

	/** 00:00 ngày 06/12/2026 giờ Việt Nam. */
	private static final Instant TOMORROW_LOCAL = Instant.parse("2026-12-05T17:00:00Z");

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
	void typedCorrectAnswerMovesUpOneBoxAndRecordsStudyDay() throws Exception {
		UUID airport = word(a, "airport", "sân bay, phi trường");
		String session = createSession(a, "DAILY", "DUE_TODAY", null);

		answerText(a, session, currentItem(a, session), "  San Bay ").andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(true))
			.andExpect(jsonPath("$.meaning").value("sân bay, phi trường"))
			.andExpect(jsonPath("$.boxBefore").value(0))
			.andExpect(jsonPath("$.boxAfter").value(1))
			.andExpect(jsonPath("$.wordStatus").value("NEEDS_REVIEW"))
			.andExpect(jsonPath("$.session.answered").value(1))
			.andExpect(jsonPath("$.session.status").value("COMPLETED"))
			.andExpect(jsonPath("$.session.current").doesNotExist())
			.andExpect(jsonPath("$.session.stats.percentCorrect").value(100))
			.andExpect(jsonPath("$.session.stats.needsReview").value(1));

		Map<String, Object> w = wordRow(airport);
		assertThat(w.get("box")).isEqualTo(1);
		assertThat(instant(w.get("next_review_at"))).isEqualTo(TOMORROW_LOCAL);
		assertThat(instant(w.get("last_reviewed_at"))).isEqualTo(START);
		Map<String, Object> item = jdbc.queryForMap(
				"select answer_text, was_due, box_before, box_after, is_correct from review_session_item where session_id = ?",
				UUID.fromString(session));
		assertThat(item).containsEntry("answer_text", "San Bay")
			.containsEntry("was_due", true)
			.containsEntry("box_before", 0)
			.containsEntry("box_after", 1)
			.containsEntry("is_correct", true);
		assertThat(wordsReviewed(a, LocalDate.parse("2026-12-05"))).isEqualTo(1);
		assertThat(jdbc.queryForObject("select completed_at from review_session where id = ?", Timestamp.class,
				UUID.fromString(session))
			.toInstant()).isEqualTo(START);
	}

	@Test
	void typedWrongOrEmptyAnswerResetsToBoxZeroDueToday() throws Exception {
		UUID airport = word(a, "airport", "sân bay");
		jdbc.update("update word set box = 3 where id = ?", airport);
		String session = createSession(a, "DAILY", "DUE_TODAY", null);

		answerText(a, session, currentItem(a, session), "   ").andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(false))
			.andExpect(jsonPath("$.meaning").value("sân bay"))
			.andExpect(jsonPath("$.boxBefore").value(3))
			.andExpect(jsonPath("$.boxAfter").value(0))
			.andExpect(jsonPath("$.wordStatus").value("NOT_REMEMBERED"))
			.andExpect(jsonPath("$.session.stats.percentCorrect").value(0))
			.andExpect(jsonPath("$.session.stats.notRemembered").value(1));
		assertThat(instant(wordRow(airport).get("next_review_at"))).isEqualTo(TODAY_LOCAL);
	}

	@Test
	void onlyTheCurrentUnansweredItemIsAccepted() throws Exception {
		word(a, "first", "thứ nhất");
		word(a, "second", "thứ hai");
		String session = createSession(a, "FLASHCARD", "DUE_TODAY", null);
		String firstItem = currentItem(a, session);
		String secondItem = JsonPath.read(sessionJson(a, session), "$.items[1].itemId");

		rate(a, session, secondItem, "MASTERED").andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ITEM_ALREADY_ANSWERED"));
		rate(a, session, firstItem, "MASTERED").andExpect(status().isOk())
			.andExpect(jsonPath("$.session.position").value(2))
			.andExpect(jsonPath("$.session.current.itemId").value(secondItem))
			.andExpect(jsonPath("$.session.status").value("IN_PROGRESS"));
		rate(a, session, firstItem, "MASTERED").andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ITEM_ALREADY_ANSWERED"));
		mockMvc.perform(a.json(post(answers(session)), "{\"itemId\": \"%s\", \"flashcardRating\": \"MASTERED\"}"
			.formatted(UUID.randomUUID()))).andExpect(status().isNotFound());

		// Phiên mới bỏ dở phiên cũ: không trả lời tiếp được phiên đã bỏ dở.
		String other = createSession(a, "DAILY", "DUE_TODAY", null);
		rate(a, session, secondItem, "MASTERED").andExpect(status().isConflict());
		// Item của phiên khác ⇒ 404.
		answerText(a, other, secondItem, "thứ hai").andExpect(status().isNotFound());
	}

	@Test
	void answerKindMustMatchTheMode() throws Exception {
		word(a, "airport", "sân bay");
		String flashcard = createSession(a, "FLASHCARD", "DUE_TODAY", null);
		answerText(a, flashcard, currentItem(a, flashcard), "sân bay").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.flashcardRating").value("NotNull"));
		String typed = createSession(a, "DAILY", "DUE_TODAY", null);
		rate(a, typed, currentItem(a, typed), "MASTERED").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.flashcardRating").value("Null"));
		mockMvc.perform(a.json(post(answers(typed)), "{\"answerText\": \"x\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.itemId").value("NotNull"));
		rate(a, typed, currentItem(a, typed), "SOMETIMES").andExpect(status().isBadRequest());
	}

	@Test
	void flashcardCountsOnlyMasteredAsCorrectAndRetryWrongStartsNewSession() throws Exception {
		word(a, "one", "một");
		UUID two = word(a, "two", "hai");
		UUID three = word(a, "three", "ba");
		jdbc.update("update word set next_review_at = next_review_at + interval '1 second' where id = ?", two);
		jdbc.update("update word set next_review_at = next_review_at + interval '2 second' where id = ?", three);
		String session = createSession(a, "FLASHCARD", "DUE_TODAY", null);

		rate(a, session, currentItem(a, session), "MASTERED").andExpect(jsonPath("$.correct").value(true))
			.andExpect(jsonPath("$.boxAfter").value(1));
		rate(a, session, currentItem(a, session), "NOT_REMEMBERED").andExpect(jsonPath("$.correct").value(false))
			.andExpect(jsonPath("$.boxAfter").value(0));
		rate(a, session, currentItem(a, session), "NEED_REVIEW").andExpect(jsonPath("$.correct").value(false))
			.andExpect(jsonPath("$.boxAfter").value(1))
			.andExpect(jsonPath("$.session.status").value("COMPLETED"));

		mockMvc.perform(get("/api/v1/review-sessions/" + session + "/summary").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("COMPLETED"))
			.andExpect(jsonPath("$.total").value(3))
			.andExpect(jsonPath("$.wrongCount").value(2))
			.andExpect(jsonPath("$.stats.correct").value(1))
			.andExpect(jsonPath("$.stats.percentCorrect").value(33))
			.andExpect(jsonPath("$.stats.mastered").value(0))
			.andExpect(jsonPath("$.stats.needsReview").value(2))
			.andExpect(jsonPath("$.stats.notRemembered").value(1))
			.andExpect(jsonPath("$.rows[*].term", contains("one", "two", "three")))
			.andExpect(jsonPath("$.rows[0].meaning").value("một"))
			.andExpect(jsonPath("$.rows[0].correct").value(true))
			.andExpect(jsonPath("$.rows[0].wordStatus").value("NEEDS_REVIEW"))
			.andExpect(jsonPath("$.rows[1].flashcardRating").value("NOT_REMEMBERED"))
			.andExpect(jsonPath("$.rows[1].wordStatus").value("NOT_REMEMBERED"));

		String body = mockMvc.perform(a.json(post("/api/v1/review-sessions/" + session + "/retry-wrong"), ""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.mode").value("FLASHCARD"))
			.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
			.andExpect(jsonPath("$.items[*].term", contains("two", "three")))
			.andExpect(jsonPath("$.current.meaning").value("hai"))
			.andReturn()
			.getResponse()
			.getContentAsString();
		UUID retry = UUID.fromString(JsonPath.read(body, "$.id"));
		assertThat(jdbc.queryForObject("select parent_session_id from review_session where id = ?", UUID.class, retry))
			.isEqualTo(UUID.fromString(session));
		assertThat(jdbc.queryForObject("select status from review_session where id = ?", String.class,
				UUID.fromString(session)))
			.isEqualTo("COMPLETED");
	}

	@Test
	void retryWithoutWrongAnswersReturnsEmptyView() throws Exception {
		word(a, "airport", "sân bay");
		String session = createSession(a, "DAILY", "DUE_TODAY", null);
		answerText(a, session, currentItem(a, session), "sân bay").andExpect(jsonPath("$.correct").value(true));

		mockMvc.perform(a.json(post("/api/v1/review-sessions/" + session + "/retry-wrong"), ""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").doesNotExist())
			.andExpect(jsonPath("$.items").isEmpty());
	}

	@Test
	void reviewingWordNotDueKeepsBoxAndScheduleButRecordsReview() throws Exception {
		UUID airport = word(a, "airport", "sân bay");
		Instant later = Instant.parse("2026-12-10T17:00:00Z");
		jdbc.update("update word set box = 2, next_review_at = ? where id = ?", Timestamp.from(later), airport);
		String session = createSession(a, "CATEGORY", "CATEGORY", travel);

		answerText(a, session, currentItem(a, session), "sân bay").andExpect(jsonPath("$.correct").value(true))
			.andExpect(jsonPath("$.boxBefore").value(2))
			.andExpect(jsonPath("$.boxAfter").value(2));
		Map<String, Object> w = wordRow(airport);
		assertThat(w.get("box")).isEqualTo(2);
		assertThat(instant(w.get("next_review_at"))).isEqualTo(later);
		assertThat(instant(w.get("last_reviewed_at"))).isEqualTo(START);
		assertThat(jdbc.queryForObject("select was_due from review_session_item where session_id = ?", Boolean.class,
				UUID.fromString(session)))
			.isFalse();
	}

	@Test
	void sameWordCountsOncePerLocalDayInWordsReviewed() throws Exception {
		word(a, "airport", "sân bay");
		String first = createSession(a, "CATEGORY", "CATEGORY", travel);
		answerText(a, first, currentItem(a, first), "sai").andExpect(status().isOk());
		String second = createSession(a, "CATEGORY", "CATEGORY", travel);
		answerText(a, second, currentItem(a, second), "sân bay").andExpect(status().isOk());
		assertThat(wordsReviewed(a, LocalDate.parse("2026-12-05"))).isEqualTo(1);

		// 00:00 ngày 06/12 giờ Việt Nam là ngày mới.
		clock.set(TOMORROW_LOCAL);
		String third = createSession(a, "CATEGORY", "CATEGORY", travel);
		answerText(a, third, currentItem(a, third), "sân bay").andExpect(status().isOk());
		assertThat(wordsReviewed(a, LocalDate.parse("2026-12-05"))).isEqualTo(1);
		assertThat(wordsReviewed(a, LocalDate.parse("2026-12-06"))).isEqualTo(1);
	}

	@Test
	void summaryHidesMeaningOfUnansweredItemsAndDeletedWordsShrinkTheSession() throws Exception {
		Map<String, UUID> ids = Map.of("one", word(a, "one", "một"), "two", word(a, "two", "hai"), "three",
				word(a, "three", "ba"));
		String session = createSession(a, "DAILY", "DUE_TODAY", null);
		String firstTerm = JsonPath.read(sessionJson(a, session), "$.current.term");
		answerText(a, session, currentItem(a, session), "không biết").andExpect(status().isOk());

		String summary = mockMvc.perform(get("/api/v1/review-sessions/" + session + "/summary").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
			.andExpect(jsonPath("$.rows[0].answered").value(true))
			.andExpect(jsonPath("$.rows[0].answerText").value("không biết"))
			.andExpect(jsonPath("$.rows[0].correct").value(false))
			.andExpect(jsonPath("$.rows[1].answered").value(false))
			.andExpect(jsonPath("$.rows[1].meaning").doesNotExist())
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(JsonPath.<String>read(summary, "$.rows[0].term")).isEqualTo(firstTerm);

		// Xóa một từ chưa trả lời (thứ tự DAILY là ngẫu nhiên nên lấy từ bảng tổng hợp).
		UUID unanswered = ids.get(JsonPath.<String>read(summary, "$.rows[2].term"));
		mockMvc.perform(delete("/api/v1/words/" + unanswered).with(a.sessionWithCsrf()))
			.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/review-sessions/" + session).with(a.session()))
			.andExpect(jsonPath("$.total").value(2))
			.andExpect(jsonPath("$.answered").value(1))
			.andExpect(jsonPath("$.position").value(2));
	}

	@Test
	void usersCannotAnswerOrReadEachOthersSessions() throws Exception {
		word(a, "airport", "sân bay");
		String session = createSession(a, "DAILY", "DUE_TODAY", null);
		String item = currentItem(a, session);

		answerText(b, session, item, "sân bay").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(get("/api/v1/review-sessions/" + session + "/summary").with(b.session()))
			.andExpect(status().isNotFound());
		mockMvc.perform(b.json(post("/api/v1/review-sessions/" + session + "/retry-wrong"), ""))
			.andExpect(status().isNotFound());
		// Phiên của A không bị ảnh hưởng.
		answerText(a, session, item, "sân bay").andExpect(status().isOk());
	}

	private String createSession(Account account, String mode, String scope, UUID categoryId) throws Exception {
		String category = categoryId == null ? "null" : "\"" + categoryId + "\"";
		String body = mockMvc.perform(account.json(post("/api/v1/review-sessions"), """
				{"mode": "%s", "scope": "%s", "categoryId": %s}""".formatted(mode, scope, category)))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	private String sessionJson(Account account, String session) throws Exception {
		return mockMvc.perform(get("/api/v1/review-sessions/" + session).with(account.session()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	private String currentItem(Account account, String session) throws Exception {
		return JsonPath.read(sessionJson(account, session), "$.current.itemId");
	}

	private static String answers(String session) {
		return "/api/v1/review-sessions/" + session + "/answers";
	}

	private ResultActions answerText(Account account, String session, String itemId, String text) throws Exception {
		return mockMvc.perform(account.json(post(answers(session)), """
				{"itemId": "%s", "answerText": "%s"}""".formatted(itemId, text)));
	}

	private ResultActions rate(Account account, String session, String itemId, String rating) throws Exception {
		return mockMvc.perform(account.json(post(answers(session)), """
				{"itemId": "%s", "flashcardRating": "%s"}""".formatted(itemId, rating)));
	}

	private Map<String, Object> wordRow(UUID wordId) {
		return jdbc.queryForMap("select box, next_review_at, last_reviewed_at from word where id = ?", wordId);
	}

	private static Instant instant(Object value) {
		return ((Timestamp) value).toInstant();
	}

	private int wordsReviewed(Account account, LocalDate day) {
		return jdbc.queryForObject("select coalesce(sum(words_reviewed), 0) from study_day where user_id = ? and day = ?",
				Integer.class, account.id(), day);
	}

	private UUID word(Account account, String term, String meaning) throws Exception {
		String body = mockMvc.perform(account.json(post("/api/v1/words"), """
				{"categoryId": "%s", "term": "%s", "meaning": "%s"}""".formatted(travel, term, meaning)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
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
