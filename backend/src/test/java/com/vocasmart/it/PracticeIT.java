package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;

import tools.jackson.databind.json.JsonMapper;

/**
 * Luyện tập theo buổi (spec {@code SPEC-lesson-practice.md}): bộ câu không lộ đáp án, chấm ở server theo
 * {@code seed}, không đổi lịch ôn, buổi ít từ trả bộ rỗng, cách ly A/B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PracticeIT {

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
	void createsQuestionsWithoutAnswersAndChecksThemOnTheServer() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));
		String reviewBefore = nextReviews(a);

		String body = mockMvc.perform(a.json(post("/api/v1/lessons/20/practice"), "{\"count\": 10}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.session").value(20))
			.andExpect(jsonPath("$.count").value(10))
			.andExpect(jsonPath("$.wordCount").value(45))
			.andExpect(jsonPath("$.questions.length()").value(10))
			.andExpect(jsonPath("$.questions[0].options.length()").value(4))
			.andExpect(jsonPath("$.questions[0].answer").doesNotExist())
			.andReturn()
			.getResponse()
			.getContentAsString();
		int seed = JsonPath.read(body, "$.seed");
		List<String> options = JsonPath.read(body, "$.questions[3].options");

		int correctCount = 0;
		Integer answer = null;
		for (int choice = 0; choice < options.size(); choice++) {
			String result = mockMvc
				.perform(a.json(post("/api/v1/lessons/20/practice/check"),
						"{\"seed\": %d, \"count\": 10, \"index\": 3, \"choice\": %d}".formatted(seed, choice)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.index").value(3))
				.andExpect(jsonPath("$.term").isNotEmpty())
				.andExpect(jsonPath("$.meaning").isNotEmpty())
				.andReturn()
				.getResponse()
				.getContentAsString();
			if (JsonPath.<Boolean>read(result, "$.correct")) {
				correctCount++;
			}
			int reported = JsonPath.read(result, "$.answer");
			assertThat(answer == null || answer == reported).isTrue();
			answer = reported;
		}
		assertThat(correctCount).isEqualTo(1);
		assertThat(nextReviews(a)).as("luyện tập không đổi lịch ôn").isEqualTo(reviewBefore);
	}

	@Test
	void sessionWithTooFewWordsGivesEmptySet() throws Exception {
		importFile(a, """
				{"format": "vocasmart-import", "version": 1, "session": 2,
				 "topics": [{"name": "Gia đình", "words": [
				   {"term": "mother", "meaning": "mẹ"}, {"term": "father", "meaning": "bố"}]}]}""");

		mockMvc.perform(a.json(post("/api/v1/lessons/2/practice"), "{}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.count").value(12))
			.andExpect(jsonPath("$.wordCount").value(2))
			.andExpect(jsonPath("$.questions.length()").value(0));
	}

	@Test
	void questionOutsideTheSetIsNotFoundAndCountIsValidated() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));

		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/check"),
					"{\"seed\": 5, \"count\": 3, \"index\": 7, \"choice\": 0}"))
			.andExpect(status().isNotFound());
		mockMvc.perform(a.json(post("/api/v1/lessons/20/practice"), "{\"count\": 31}"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(a.json(post("/api/v1/lessons/21/practice"), "{}")).andExpect(status().isNotFound());
	}

	@Test
	void otherUsersLessonIsNotFound() throws Exception {
		importFile(b, file("mistral-session20-v3-topics.json"));

		mockMvc.perform(a.json(post("/api/v1/lessons/20/practice"), "{}")).andExpect(status().isNotFound());
		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/check"),
					"{\"seed\": 5, \"count\": 3, \"index\": 0, \"choice\": 0}"))
			.andExpect(status().isNotFound());
	}

	// ---------------------------------------------------------------- helpers

	private void importFile(Account account, String content) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("content", content);
		body.put("options", Map.of());
		mockMvc.perform(account.json(post("/api/v1/imports"), JSON.writeValueAsString(body)))
			.andExpect(status().isCreated());
	}

	private static String file(String name) throws IOException {
		try (InputStream in = PracticeIT.class.getResourceAsStream("/import/" + name)) {
			assertThat(in).as(name).isNotNull();
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private String nextReviews(Account account) {
		return String.valueOf(jdbc.queryForList("select box, next_review_at from word where user_id = ? order by id",
				account.id()));
	}

}
