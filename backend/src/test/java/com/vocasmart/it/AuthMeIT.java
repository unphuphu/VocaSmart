package com.vocasmart.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
 * {@code GET /auth/me}: {@code streak} và {@code today} theo múi giờ người dùng quanh nửa đêm (kiến trúc mục 7.3, 10),
 * ngày học ghi khi thêm từ, cách ly A/B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, AuthMeIT.ClockOverride.class })
class AuthMeIT {

	/** 23:59 ngày 05/12/2026 ở Asia/Ho_Chi_Minh (UTC+7). */
	private static final Instant BEFORE_MIDNIGHT_VN = Instant.parse("2026-12-05T16:59:00Z");

	/** 00:00 ngày 06/12/2026 ở Asia/Ho_Chi_Minh; ở UTC vẫn là ngày 05/12. */
	private static final Instant MIDNIGHT_VN = Instant.parse("2026-12-05T17:00:00Z");

	private static final LocalDate DEC_3 = LocalDate.parse("2026-12-03");

	private static final LocalDate DEC_4 = LocalDate.parse("2026-12-04");

	private static final LocalDate DEC_5 = LocalDate.parse("2026-12-05");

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
		clock.set(BEFORE_MIDNIGHT_VN);
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
	}

	@Test
	void newUserHasZeroStreakAndTodayInVietnamTime() throws Exception {
		me(a).andExpect(jsonPath("$.streak").value(0)).andExpect(jsonPath("$.today").value("2026-12-05"));
	}

	@Test
	void studiedOnlyYesterdayKeepsStreakUntilLocalMidnightThenResets() throws Exception {
		studyDay(a, DEC_3);
		studyDay(a, DEC_4);

		me(a).andExpect(jsonPath("$.today").value("2026-12-05")).andExpect(jsonPath("$.streak").value(2));

		clock.set(MIDNIGHT_VN);
		me(a).andExpect(jsonPath("$.today").value("2026-12-06")).andExpect(jsonPath("$.streak").value(0));
	}

	@Test
	void addingAWordJustBeforeLocalMidnightCountsForThatDayAndCarriesIntoTheNextDay() throws Exception {
		studyDay(a, DEC_3);
		studyDay(a, DEC_4);
		UUID category = category(a, "Du lịch");

		addWord(a, category, "airport");
		me(a).andExpect(jsonPath("$.today").value("2026-12-05")).andExpect(jsonPath("$.streak").value(3));

		clock.set(MIDNIGHT_VN);
		me(a).andExpect(jsonPath("$.today").value("2026-12-06")).andExpect(jsonPath("$.streak").value(3));

		addWord(a, category, "ticket");
		me(a).andExpect(jsonPath("$.streak").value(4));
	}

	@Test
	void dayBoundaryFollowsTheUsersOwnTimezone() throws Exception {
		jdbc.update("update app_user set timezone = 'America/New_York' where id = ?", a.id());
		studyDay(a, DEC_4);
		// 00:00 ngày 06/12 ở Việt Nam là 12:00 ngày 05/12 ở New York (UTC-5): hôm qua (04/12) có học.
		clock.set(MIDNIGHT_VN);
		me(a).andExpect(jsonPath("$.today").value("2026-12-05")).andExpect(jsonPath("$.streak").value(1));

		// 23:59 ngày 05/12 ở New York là 04:59 UTC ngày 06/12.
		clock.set(Instant.parse("2026-12-06T04:59:00Z"));
		me(a).andExpect(jsonPath("$.today").value("2026-12-05")).andExpect(jsonPath("$.streak").value(1));

		clock.set(Instant.parse("2026-12-06T05:00:00Z"));
		me(a).andExpect(jsonPath("$.today").value("2026-12-06")).andExpect(jsonPath("$.streak").value(0));
	}

	@Test
	void gapBreaksStreakAndFutureDaysAreIgnored() throws Exception {
		studyDay(a, DEC_5);
		studyDay(a, DEC_3);
		studyDay(a, LocalDate.parse("2026-12-02"));
		studyDay(a, LocalDate.parse("2026-12-06"));

		me(a).andExpect(jsonPath("$.streak").value(1));
	}

	@Test
	void streakOnlyCountsTheCurrentUsersStudyDays() throws Exception {
		studyDay(a, DEC_4);
		studyDay(a, DEC_5);

		me(a).andExpect(jsonPath("$.streak").value(2));
		me(b).andExpect(jsonPath("$.streak").value(0));
	}

	@Test
	void loginResponseAlsoCarriesStreak() throws Exception {
		studyDay(a, DEC_5);

		mockMvc
			.perform(post("/api/v1/auth/login").with(RealCsrf.realCsrf(mockMvc))
				.contentType("application/json")
				.content("""
						{"username": "%s", "password": "matkhau123"}""".formatted(a.username())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.streak").value(1))
			.andExpect(jsonPath("$.today").value("2026-12-05"));
	}

	private ResultActions me(Account account) throws Exception {
		return mockMvc.perform(get("/api/v1/auth/me").with(account.session())).andExpect(status().isOk());
	}

	private void studyDay(Account account, LocalDate day) {
		jdbc.update("insert into study_day (user_id, day, words_added) values (?, ?, 1)", account.id(), day);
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

	private void addWord(Account account, UUID category, String term) throws Exception {
		mockMvc.perform(account.json(post("/api/v1/words"), """
				{"categoryId": "%s", "term": "%s", "meaning": "nghĩa"}""".formatted(category, term)))
			.andExpect(status().isCreated());
	}

	@TestConfiguration
	static class ClockOverride {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock(BEFORE_MIDNIGHT_VN);
		}

	}

}
