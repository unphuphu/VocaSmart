package com.vocasmart.it;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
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
 * {@code GET /dashboard} và {@code GET /dashboard/calendar} với dữ liệu dựng sẵn (kiến trúc mục 7.6): số đến hạn và đã
 * ôn hôm nay theo múi giờ người dùng, thẻ flashcard mẫu, 3 danh mục nhiều từ cần ôn nhất, dòng ngữ pháp, lịch tháng,
 * trạng thái trống của người dùng mới (PRD 3.2), cách ly A/B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, DashboardIT.ClockOverride.class })
class DashboardIT {

	/** 09:00 ngày 05/12/2026 ở Asia/Ho_Chi_Minh (UTC+7). */
	private static final Instant START = Instant.parse("2026-12-05T02:00:00Z");

	/** 00:00 ngày 05/12/2026 giờ Việt Nam. */
	private static final Instant START_OF_TODAY = Instant.parse("2026-12-04T17:00:00Z");

	/** 00:00 ngày 06/12/2026 giờ Việt Nam; ở UTC vẫn là ngày 05/12. */
	private static final Instant LOCAL_MIDNIGHT = Instant.parse("2026-12-05T17:00:00Z");

	private static final LocalDate TODAY = LocalDate.parse("2026-12-05");

	private static final String TENSE = "00000000-0000-4000-a000-0000000000%02d";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	private Account a;

	private Account b;

	@BeforeEach
	void setUp() throws Exception {
		clock.set(START);
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
	}

	@Test
	void newUserSeesEmptyDashboard() throws Exception {
		dashboard(a).andExpect(jsonPath("$.displayName").value("Người thử"))
			.andExpect(jsonPath("$.today").value("2026-12-05"))
			.andExpect(jsonPath("$.dueToday").value(0))
			.andExpect(jsonPath("$.reviewedToday").value(0))
			.andExpect(jsonPath("$.dailyGoal").value(25))
			.andExpect(jsonPath("$.totalWords").value(0))
			.andExpect(jsonPath("$.categoryCount").value(0))
			.andExpect(jsonPath("$.sampleCard").isEmpty())
			.andExpect(jsonPath("$.categories", empty()))
			.andExpect(jsonPath("$.grammar.tenseCount").value(12))
			.andExpect(jsonPath("$.grammar.structureCount").value(0))
			.andExpect(jsonPath("$.grammar.learnedTenses").value(0))
			.andExpect(jsonPath("$.grammar.currentTense.id").value(tense(1)))
			.andExpect(jsonPath("$.grammar.currentTense.titleVi").value("Hiện tại đơn"))
			.andExpect(jsonPath("$.grammar.currentTense.titleEn").value("Present Simple"));
	}

	@Test
	void countsSampleCardAndTopCategoriesFollowSeededData() throws Exception {
		UUID travel = category(a, "Du lịch");
		UUID ielts = category(a, "IELTS Writing");
		UUID tech = category(a, "Công nghệ");
		UUID food = category(a, "Ẩm thực");
		// Du lịch: 3/3 đến hạn, trong đó "airport" đến hạn sớm nhất.
		jdbc.update("""
				insert into word (user_id, category_id, term, part_of_speech, meaning_text, example, example_meaning,
				                  next_review_at)
				values (?, ?, 'airport', 'NOUN', 'sân bay', 'The airport is busy.', 'Sân bay đông đúc.', ?)
				""", a.id(), travel, Timestamp.from(Instant.parse("2026-12-01T03:00:00Z")));
		word(a, travel, "ticket", START_OF_TODAY);
		word(a, travel, "luggage", LOCAL_MIDNIGHT.minusSeconds(1));
		// IELTS: 1/4 đến hạn. 00:00 ngày mai là chưa đến hạn.
		word(a, ielts, "resilient", START_OF_TODAY);
		word(a, ielts, "coherent", LOCAL_MIDNIGHT);
		word(a, ielts, "cohesive", LOCAL_MIDNIGHT.plusSeconds(86_400 * 3));
		word(a, ielts, "lexical", LOCAL_MIDNIGHT.plusSeconds(86_400 * 7));
		// Công nghệ: 2/2 đến hạn. Ẩm thực: 0/1.
		word(a, tech, "server", START_OF_TODAY);
		word(a, tech, "deploy", START_OF_TODAY);
		word(a, food, "noodle", LOCAL_MIDNIGHT);
		studyDay(a, TODAY, 4);
		studyDay(a, TODAY.minusDays(1), 9);
		jdbc.update("update app_user set daily_goal = 30 where id = ?", a.id());

		dashboard(a).andExpect(jsonPath("$.dueToday").value(6))
			.andExpect(jsonPath("$.reviewedToday").value(4))
			.andExpect(jsonPath("$.dailyGoal").value(30))
			.andExpect(jsonPath("$.totalWords").value(10))
			.andExpect(jsonPath("$.categoryCount").value(4))
			.andExpect(jsonPath("$.sampleCard.term").value("airport"))
			.andExpect(jsonPath("$.sampleCard.wordId").isString())
			.andExpect(jsonPath("$.sampleCard.partOfSpeech").value("NOUN"))
			.andExpect(jsonPath("$.sampleCard.meaning").value("sân bay"))
			.andExpect(jsonPath("$.sampleCard.example").value("The airport is busy."))
			.andExpect(jsonPath("$.sampleCard.exampleMeaning").value("Sân bay đông đúc."))
			.andExpect(jsonPath("$.sampleCard.categoryId").value(travel.toString()))
			.andExpect(jsonPath("$.sampleCard.categoryName").value("Du lịch"))
			.andExpect(jsonPath("$.categories[*].name", contains("Du lịch", "Công nghệ", "IELTS Writing")))
			.andExpect(jsonPath("$.categories[*].dueCount", contains(3, 2, 1)))
			.andExpect(jsonPath("$.categories[*].wordCount", contains(3, 2, 4)))
			.andExpect(jsonPath("$.categories[0].id").value(travel.toString()));
	}

	@Test
	void categoriesWithoutDueWordsStillFillTheListAndSampleCardIsNullWhenNothingIsDue() throws Exception {
		UUID food = category(a, "Ẩm thực");
		category(a, "Rỗng");
		word(a, food, "noodle", LOCAL_MIDNIGHT);

		dashboard(a).andExpect(jsonPath("$.dueToday").value(0))
			.andExpect(jsonPath("$.totalWords").value(1))
			.andExpect(jsonPath("$.sampleCard").isEmpty())
			.andExpect(jsonPath("$.categories[*].name", contains("Ẩm thực", "Rỗng")))
			.andExpect(jsonPath("$.categories[*].dueCount", contains(0, 0)))
			.andExpect(jsonPath("$.categories[*].wordCount", contains(1, 0)));
	}

	@Test
	void todayFollowsTheUsersTimezoneAroundLocalMidnight() throws Exception {
		UUID travel = category(a, "Du lịch");
		word(a, travel, "ticket", START_OF_TODAY);
		word(a, travel, "tomorrow", LOCAL_MIDNIGHT);
		studyDay(a, TODAY, 5);

		clock.set(LOCAL_MIDNIGHT.minusSeconds(60));
		dashboard(a).andExpect(jsonPath("$.today").value("2026-12-05"))
			.andExpect(jsonPath("$.dueToday").value(1))
			.andExpect(jsonPath("$.reviewedToday").value(5));

		clock.set(LOCAL_MIDNIGHT);
		dashboard(a).andExpect(jsonPath("$.today").value("2026-12-06"))
			.andExpect(jsonPath("$.dueToday").value(2))
			.andExpect(jsonPath("$.reviewedToday").value(0))
			.andExpect(jsonPath("$.sampleCard.term").value("ticket"));
	}

	@Test
	void reviewingAWordThroughTheApiRaisesReviewedToday() throws Exception {
		UUID travel = category(a, "Du lịch");
		mockMvc.perform(a.json(post("/api/v1/words"), """
				{"categoryId": "%s", "term": "airport", "meaning": "sân bay"}""".formatted(travel)))
			.andExpect(status().isCreated());
		dashboard(a).andExpect(jsonPath("$.dueToday").value(1)).andExpect(jsonPath("$.reviewedToday").value(0));

		String session = mockMvc.perform(a.json(post("/api/v1/review-sessions"), """
				{"mode": "FLASHCARD", "scope": "DUE_TODAY"}"""))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		mockMvc.perform(a.json(post("/api/v1/review-sessions/{id}/answers", (String) JsonPath.read(session, "$.id")),
				"""
						{"itemId": "%s", "flashcardRating": "MASTERED"}""".formatted((String) JsonPath.read(session,
						"$.current.itemId"))))
			.andExpect(status().isOk());

		dashboard(a).andExpect(jsonPath("$.dueToday").value(0))
			.andExpect(jsonPath("$.reviewedToday").value(1))
			.andExpect(jsonPath("$.sampleCard").isEmpty());
	}

	@Test
	void grammarLineShowsLatestReviewingTenseThenFirstNotStartedAndCountsOnlyLearnedTenses() throws Exception {
		progress(a, 1, "LEARNED", "2026-12-01T00:00:00Z");
		progress(a, 2, "LEARNED", "2026-12-01T00:00:00Z");
		progress(a, 3, "REVIEWING", "2026-12-02T00:00:00Z");
		progress(a, 4, "REVIEWING", "2026-12-04T00:00:00Z");
		progress(a, 6, "NOT_STARTED", "2026-12-04T05:00:00Z");
		UUID structure = structure(a, "Câu điều kiện loại 2 (Second Conditional)");
		progress(a, structure, "LEARNED", "2026-12-05T00:00:00Z");
		structure(b, "Câu bị động (Passive Voice)");
		structure(b, "Câu tường thuật (Reported Speech)");

		dashboard(a).andExpect(jsonPath("$.grammar.tenseCount").value(12))
			.andExpect(jsonPath("$.grammar.structureCount").value(1))
			.andExpect(jsonPath("$.grammar.learnedTenses").value(2))
			.andExpect(jsonPath("$.grammar.currentTense.id").value(tense(4)))
			.andExpect(jsonPath("$.grammar.currentTense.titleVi").value("Hiện tại hoàn thành tiếp diễn"));

		// Không còn thì REVIEWING ⇒ thì NOT_STARTED đầu tiên theo thứ tự hiển thị.
		jdbc.update("update grammar_progress set status = 'LEARNED' where user_id = ? and status = 'REVIEWING'",
				a.id());
		dashboard(a).andExpect(jsonPath("$.grammar.learnedTenses").value(4))
			.andExpect(jsonPath("$.grammar.currentTense.id").value(tense(5)))
			.andExpect(jsonPath("$.grammar.currentTense.titleVi").value("Quá khứ đơn"));

		for (int n = 5; n <= 12; n++) {
			progress(a, n, "LEARNED", "2026-12-05T01:00:00Z");
		}
		dashboard(a).andExpect(jsonPath("$.grammar.learnedTenses").value(12))
			.andExpect(jsonPath("$.grammar.currentTense").isEmpty());

		dashboard(b).andExpect(jsonPath("$.grammar.structureCount").value(2))
			.andExpect(jsonPath("$.grammar.learnedTenses").value(0))
			.andExpect(jsonPath("$.grammar.currentTense.id").value(tense(1)));
	}

	@Test
	void dashboardOnlyCountsTheCallersData() throws Exception {
		UUID mine = category(a, "Của A");
		word(a, mine, "mine", START_OF_TODAY);
		studyDay(a, TODAY, 1);
		UUID theirs = category(b, "Của B");
		jdbc.update("""
				insert into word (user_id, category_id, term, meaning_text, next_review_at)
				values (?, ?, 'theirs', 'của họ', ?)
				""", b.id(), theirs, Timestamp.from(Instant.parse("2026-11-01T00:00:00Z")));
		word(b, theirs, "second", START_OF_TODAY);
		word(b, theirs, "third", START_OF_TODAY);
		studyDay(b, TODAY, 7);
		progress(b, 1, "LEARNED", "2026-12-01T00:00:00Z");

		dashboard(a).andExpect(jsonPath("$.dueToday").value(1))
			.andExpect(jsonPath("$.reviewedToday").value(1))
			.andExpect(jsonPath("$.totalWords").value(1))
			.andExpect(jsonPath("$.categoryCount").value(1))
			.andExpect(jsonPath("$.sampleCard.term").value("mine"))
			.andExpect(jsonPath("$.categories[*].name", contains("Của A")))
			.andExpect(jsonPath("$.grammar.learnedTenses").value(0));
		dashboard(b).andExpect(jsonPath("$.dueToday").value(3))
			.andExpect(jsonPath("$.reviewedToday").value(7))
			.andExpect(jsonPath("$.sampleCard.term").value("theirs"))
			.andExpect(jsonPath("$.categories[*].name", contains("Của B")))
			.andExpect(jsonPath("$.grammar.learnedTenses").value(1));
	}

	@Test
	void calendarListsStudiedDaysOfTheMonthOnly() throws Exception {
		studyDay(a, LocalDate.parse("2026-11-30"), 1);
		studyDay(a, LocalDate.parse("2026-12-01"), 2);
		studyDay(a, LocalDate.parse("2026-12-03"), 0);
		studyDay(a, LocalDate.parse("2026-12-31"), 3);
		studyDay(a, LocalDate.parse("2027-01-01"), 1);
		studyDay(b, LocalDate.parse("2026-12-02"), 5);

		calendar(a, "2026-12").andExpect(jsonPath("$.month").value("2026-12"))
			.andExpect(jsonPath("$.today").value("2026-12-05"))
			.andExpect(jsonPath("$.studiedDates", contains("2026-12-01", "2026-12-03", "2026-12-31")))
			.andExpect(jsonPath("$.studiedDays").value(3))
			.andExpect(jsonPath("$.totalDays").value(31));
		calendar(a, "2026-02").andExpect(jsonPath("$.studiedDates", empty()))
			.andExpect(jsonPath("$.studiedDays").value(0))
			.andExpect(jsonPath("$.totalDays").value(28));
		calendar(a, "2028-02").andExpect(jsonPath("$.totalDays").value(29));
		calendar(b, "2026-12").andExpect(jsonPath("$.studiedDates", contains("2026-12-02")))
			.andExpect(jsonPath("$.studiedDays").value(1));
	}

	@Test
	void calendarWithoutMonthUsesTheCurrentMonthInTheUsersTimezone() throws Exception {
		// 23:30 ngày 31/12/2026 UTC là 06:30 ngày 01/01/2027 ở Việt Nam.
		clock.set(Instant.parse("2026-12-31T23:30:00Z"));
		studyDay(a, LocalDate.parse("2027-01-01"), 1);

		mockMvc.perform(get("/api/v1/dashboard/calendar").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.month").value("2027-01"))
			.andExpect(jsonPath("$.today").value("2027-01-01"))
			.andExpect(jsonPath("$.studiedDates", contains("2027-01-01")))
			.andExpect(jsonPath("$.totalDays").value(31));
	}

	@Test
	void malformedMonthIsRejected() throws Exception {
		for (String month : new String[] { "2026-13", "2026-00", "2026-1", "12-2026", "2026-12-01", "abc", "" }) {
			mockMvc.perform(get("/api/v1/dashboard/calendar").param("month", month).with(a.session()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.errors.month").value("Pattern"));
		}
	}

	@Test
	void anonymousCallsAreRejected() throws Exception {
		mockMvc.perform(get("/api/v1/dashboard")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/dashboard/calendar").param("month", "2026-12"))
			.andExpect(status().isUnauthorized());
	}

	private ResultActions dashboard(Account account) throws Exception {
		return mockMvc.perform(get("/api/v1/dashboard").with(account.session())).andExpect(status().isOk());
	}

	private ResultActions calendar(Account account, String month) throws Exception {
		return mockMvc.perform(get("/api/v1/dashboard/calendar").param("month", month).with(account.session()))
			.andExpect(status().isOk());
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

	private void word(Account account, UUID categoryId, String term, Instant nextReviewAt) {
		jdbc.update("""
				insert into word (user_id, category_id, term, meaning_text, next_review_at)
				values (?, ?, ?, 'nghĩa', ?)
				""", account.id(), categoryId, term, Timestamp.from(nextReviewAt));
	}

	private void studyDay(Account account, LocalDate day, int wordsReviewed) {
		jdbc.update("""
				insert into study_day (user_id, day, words_reviewed, words_added) values (?, ?, ?, 1)
				on conflict (user_id, day) do update set words_reviewed = excluded.words_reviewed
				""", account.id(), day, wordsReviewed);
	}

	private UUID structure(Account account, String title) throws Exception {
		String body = mockMvc.perform(account.json(post("/api/v1/grammar"), """
				{"title": "%s", "formula": "S + V", "description": "Mô tả.", "example": "Example."}"""
			.formatted(title)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private void progress(Account account, int tenseNumber, String status, String updatedAt) {
		progress(account, UUID.fromString(tense(tenseNumber)), status, updatedAt);
	}

	private void progress(Account account, UUID topicId, String status, String updatedAt) {
		jdbc.update("""
				insert into grammar_progress (user_id, topic_id, status, updated_at) values (?, ?, ?, ?)
				on conflict (user_id, topic_id) do update set status = excluded.status, updated_at = excluded.updated_at
				""", account.id(), topicId, status, Timestamp.from(Instant.parse(updatedAt)));
	}

	private static String tense(int number) {
		return TENSE.formatted(number);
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
