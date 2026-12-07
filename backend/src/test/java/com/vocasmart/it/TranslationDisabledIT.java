package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
 * Cờ {@code vocasmart.features.translation} tắt (mặc định ở v1.0) ⇒ {@code POST /translations} trả {@code 404
 * NOT_FOUND}, kể cả khi body sai (cờ kiểm trước khi đọc body) và không tốn lượt (kiến trúc mục 3.4).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TranslationDisabledIT {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	private Account a;

	@BeforeEach
	void setUp() throws Exception {
		a = new TestAccounts(mockMvc, jdbc).register();
	}

	@Test
	void endpointIs404() throws Exception {
		mockMvc.perform(a.json(post(TranslationIT.BASE), "{\"text\": \"Hello\", \"direction\": \"EN_VI\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		assertThat(jdbc.queryForObject("select count(*) from ai_usage_daily where user_id = ?", Integer.class, a.id()))
			.isZero();
	}

	@Test
	void invalidBodyStillLooksLikeAMissingEndpoint() throws Exception {
		mockMvc.perform(a.json(post(TranslationIT.BASE), "{\"text\": \"\", \"direction\": \"XX\"}"))
			.andExpect(status().isNotFound());
		mockMvc.perform(a.json(post(TranslationIT.BASE), "khong phai json")).andExpect(status().isNotFound());
	}

	@Test
	void meReportsTranslationDisabled() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.features.translation").value(false));
	}

}
