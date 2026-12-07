package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.vocasmart.it.TestAccounts.Account;

/**
 * Cờ {@code vocasmart.features.shadowing} tắt (mặc định ở v1.0) ⇒ cả 3 endpoint Shadowing trả {@code 404 NOT_FOUND}
 * (kiến trúc mục 3.4, PLAN Task 39), kể cả khi tham số hay body sai. Dùng cấu hình mặc định nên chung context với các
 * IT khác.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ShadowingDisabledIT {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	private Account a;

	private UUID lesson;

	@BeforeEach
	void setUp() throws Exception {
		a = new TestAccounts(mockMvc, jdbc).register();
		lesson = ShadowingIT.lessonId(jdbc, "OFFICE", 1);
	}

	@Test
	void everyShadowingEndpointIs404() throws Exception {
		mockMvc.perform(get(ShadowingIT.BASE).with(a.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(get(ShadowingIT.BASE).param("topic", "OFFICE").with(a.session()))
			.andExpect(status().isNotFound());
		mockMvc.perform(get(ShadowingIT.BASE + "/" + lesson).with(a.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(a.json(post(ShadowingIT.BASE + "/" + lesson + "/attempts"),
				ShadowingIT.scores("[1, 80, 80, 80]")))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		assertThat(jdbc.queryForObject("select count(*) from shadowing_attempt where user_id = ?", Integer.class,
				a.id())).isZero();
	}

	@Test
	void invalidInputStillLooksLikeAMissingEndpoint() throws Exception {
		mockMvc.perform(get(ShadowingIT.BASE).param("topic", "MOVIES").with(a.session()))
			.andExpect(status().isNotFound());
		mockMvc.perform(a.json(post(ShadowingIT.BASE + "/" + lesson + "/attempts"), "{\"sentences\": []}"))
			.andExpect(status().isNotFound());
	}

	@Test
	void meReportsShadowingDisabled() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.features.shadowing").value(false));
	}

}
