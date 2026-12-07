package com.vocasmart.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
 * Cờ {@code vocasmart.features.chat} tắt (mặc định ở v1.0, không có cổng AI) ⇒ mọi endpoint Chat trả
 * {@code 404 NOT_FOUND} (kiến trúc mục 3.4), kể cả khi body sai. Dùng cấu hình mặc định nên chung context với các IT
 * khác.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ConversationDisabledIT {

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
	void everyChatEndpointIs404() throws Exception {
		UUID id = UUID.randomUUID();
		mockMvc.perform(get("/api/v1/chat/suggested-topics").with(a.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(get(ConversationIT.BASE).with(a.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(get(ConversationIT.BASE + "/" + id).with(a.session())).andExpect(status().isNotFound());
		mockMvc.perform(a.json(post(ConversationIT.BASE), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(a.json(post(ConversationIT.BASE), "{\"topicInput\": \"\"}")).andExpect(status().isNotFound());
		mockMvc.perform(a.json(delete(ConversationIT.BASE + "/" + id), "")).andExpect(status().isNotFound());
		// Gửi tin (SSE): tắt cờ thì 404 ngay cả khi body sai, không mở stream.
		mockMvc.perform(a.json(post(ConversationIT.BASE + "/" + id + "/messages"), "{\"content\": \"Hello\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(a.json(post(ConversationIT.BASE + "/" + id + "/messages"), "{\"content\": \"\"}"))
			.andExpect(status().isNotFound());
	}

	@Test
	void meReportsChatDisabled() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.features.chat").value(false));
	}

}
