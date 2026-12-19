package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
 * {@code seed} (trắc nghiệm, gõ từ, bài soạn sẵn), không đổi lịch ôn, buổi ít từ chỉ có dạng gõ, bài tập soạn sẵn nhập
 * từ file không trùng khi nhập lại và mất khi hoàn tác, cách ly A/B.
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
			.andExpect(jsonPath("$.exerciseCount").value(0))
			.andExpect(jsonPath("$.questions.length()").value(10))
			.andExpect(jsonPath("$.questions[0].options.length()").value(4))
			.andExpect(jsonPath("$.questions[0].answer").doesNotExist())
			.andExpect(jsonPath("$.questions[0].answerText").doesNotExist())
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
	void typedQuestionsAreCheckedByText() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));

		String body = mockMvc.perform(a.json(post("/api/v1/lessons/20/practice"), "{\"count\": 60}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.questions.length()").value(60))
			.andReturn()
			.getResponse()
			.getContentAsString();
		int seed = JsonPath.read(body, "$.seed");
		List<Integer> dictation = JsonPath.read(body, "$.questions[?(@.type == 'DICTATION')].index");
		List<String> prompts = JsonPath.read(body, "$.questions[?(@.type == 'DICTATION')].prompt");
		List<String> hints = JsonPath.read(body, "$.questions[?(@.type == 'DICTATION')].hint");
		assertThat(dictation).isNotEmpty();
		assertThat(hints.getFirst()).startsWith(prompts.getFirst().substring(0, 1));

		String check = "{\"seed\": %d, \"count\": 60, \"index\": %d, \"answer\": %s}";
		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/check"),
					check.formatted(seed, dictation.getFirst(),
							JSON.writeValueAsString("  " + prompts.getFirst().toUpperCase(Locale.ROOT) + " "))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(true))
			.andExpect(jsonPath("$.answer").value(nullValue()))
			.andExpect(jsonPath("$.answerText").value(prompts.getFirst()))
			.andExpect(jsonPath("$.term").value(prompts.getFirst()));
		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/check"),
					check.formatted(seed, dictation.getFirst(), "\"zzz\"")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(false));
		// Bỏ qua câu (không gửi câu trả lời) ⇒ sai.
		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/check"),
					"{\"seed\": %d, \"count\": 60, \"index\": %d}".formatted(seed, dictation.getFirst())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(false));
	}

	@Test
	void authoredExercisesAreImportedPractisedAndUndone() throws Exception {
		String lesson = """
				{"format": "vocasmart-import", "version": 1, "session": 3,
				 "topics": [{"name": "Tuyển dụng", "words": [
				   {"term": "applicant", "meaning": "ứng viên"}, {"term": "salary", "meaning": "lương"},
				   {"term": "hire", "meaning": "tuyển dụng"}, {"term": "bonus", "meaning": "tiền thưởng"}]}],
				 "exercises": [
				   {"type": "MCQ", "skill": "GRAMMAR", "toeicPart": 5, "question": "All ___ must sign the form.",
				    "options": ["apply", "applicable", "applications", "applicants"], "answer": 3,
				    "explanation": "Cần danh từ chỉ người."},
				   {"type": "MCQ", "skill": "LISTENING", "toeicPart": 2, "audioText": "Where is the interview?",
				    "options": ["In room 5.", "At ten.", "Yes, I did."], "answer": 0},
				   {"type": "MCQ", "question": "Câu lỗi", "options": ["a"], "answer": 0},
				   {"question": 42, "options": "sai kiểu", "answer": "B"}]}""";
		String result = importFile(a, lesson);
		assertThat(JsonPath.<Integer>read(result, "$.exercisesCreated")).isEqualTo(2);
		assertThat(count("select count(*) from lesson_exercise where user_id = ?", a)).isEqualTo(2);

		// Nhập lại cùng bài (thêm nguồn để nội dung khác đi): không thêm bản sao.
		String again = importFile(a, lesson.replace("\"session\": 3,", "\"session\": 3, \"source\": \"lần 2\","));
		assertThat(JsonPath.<Integer>read(again, "$.exercisesCreated")).isZero();
		assertThat(count("select count(*) from lesson_exercise where user_id = ?", a)).isEqualTo(2);

		String body = mockMvc.perform(a.json(post("/api/v1/lessons/3/practice"), "{\"count\": 30}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.exerciseCount").value(2))
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(JsonPath.<List<String>>read(body, "$.questions[?(@.type == 'PART5')].prompt"))
			.containsExactly("All ___ must sign the form.");
		assertThat(JsonPath.<List<String>>read(body, "$.questions[?(@.type == 'PART2')].prompt"))
			.containsExactly("Where is the interview?");
		int seed = JsonPath.read(body, "$.seed");
		List<Integer> part5 = JsonPath.read(body, "$.questions[?(@.type == 'PART5')].index");
		List<List<String>> options = JsonPath.read(body, "$.questions[?(@.type == 'PART5')].options");
		int correct = options.getFirst().indexOf("applicants");
		mockMvc
			.perform(a.json(post("/api/v1/lessons/3/practice/check"),
					"{\"seed\": %d, \"count\": 30, \"index\": %d, \"choice\": %d}".formatted(seed,
							part5.getFirst(), correct)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(true))
			.andExpect(jsonPath("$.answer").value(correct))
			.andExpect(jsonPath("$.answerText").value("applicants"))
			.andExpect(jsonPath("$.explanation").value("Cần danh từ chỉ người."))
			.andExpect(jsonPath("$.term").value(nullValue()));

		// Hoàn tác lần nhập đầu (lần đã tạo bài tập) xóa bài tập của lần đó; B không thấy buổi của A.
		String importId = JsonPath.read(result, "$.importId");
		mockMvc.perform(delete("/api/v1/imports/" + importId).with(a.sessionWithCsrf())).andExpect(status().isOk());
		assertThat(count("select count(*) from lesson_exercise where user_id = ?", a)).isZero();
		mockMvc.perform(b.json(post("/api/v1/lessons/3/practice"), "{}")).andExpect(status().isNotFound());
	}

	/** Q63: mở bộ câu ⇒ Đang học; làm xong bộ từ 20 câu đúng từ 80% ⇒ Đã học, lưu điểm cao nhất và ngày luyện tập. */
	@Test
	void finishingASetRecordsTheScoreAndMarksTheLessonDone() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));
		String reviewBefore = nextReviews(a);

		String body = mockMvc.perform(a.json(post("/api/v1/lessons/20/practice"), "{\"count\": 20}"))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		int seed = JsonPath.read(body, "$.seed");
		List<Map<String, Object>> questions = JsonPath.read(body, "$.questions");
		assertThat(lessonStatus(a, 20)).isEqualTo("IN_PROGRESS");

		// Nộp trống: 0%, không đạt, buổi vẫn Đang học.
		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/finish"),
					"{\"seed\": %d, \"count\": 20, \"answers\": []}".formatted(seed)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(0))
			.andExpect(jsonPath("$.total").value(20))
			.andExpect(jsonPath("$.percent").value(0))
			.andExpect(jsonPath("$.passed").value(false))
			.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
			.andExpect(jsonPath("$.statusChanged").value(false));

		// Lấy đáp án qua /check rồi nộp đúng 17/20 câu (85%).
		List<Map<String, Object>> answers = new ArrayList<>();
		for (Map<String, Object> q : questions) {
			int index = (Integer) q.get("index");
			String result = mockMvc
				.perform(a.json(post("/api/v1/lessons/20/practice/check"),
						"{\"seed\": %d, \"count\": 20, \"index\": %d}".formatted(seed, index)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
			if (index >= 17) {
				continue;
			}
			Map<String, Object> answer = new LinkedHashMap<>();
			answer.put("index", index);
			Integer choice = JsonPath.read(result, "$.answer");
			if (choice != null) {
				answer.put("choice", choice);
			}
			else {
				answer.put("answer", JsonPath.<String>read(result, "$.answerText"));
			}
			answers.add(answer);
		}
		Map<String, Object> finish = new LinkedHashMap<>();
		finish.put("seed", seed);
		finish.put("count", 20);
		finish.put("answers", answers);
		mockMvc.perform(a.json(post("/api/v1/lessons/20/practice/finish"), JSON.writeValueAsString(finish)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.correct").value(17))
			.andExpect(jsonPath("$.percent").value(85))
			.andExpect(jsonPath("$.passed").value(true))
			.andExpect(jsonPath("$.status").value("DONE"))
			.andExpect(jsonPath("$.statusChanged").value(true));

		mockMvc.perform(get("/api/v1/lessons").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].status").value("DONE"))
			.andExpect(jsonPath("$.items[0].practiceBestPercent").value(85))
			.andExpect(jsonPath("$.items[0].lastPracticedOn").isNotEmpty());
		// Nộp lại điểm thấp hơn: giữ điểm cao nhất, buổi vẫn Đã học.
		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/finish"),
					"{\"seed\": %d, \"count\": 20, \"answers\": []}".formatted(seed)))
			.andExpect(jsonPath("$.status").value("DONE"))
			.andExpect(jsonPath("$.statusChanged").value(false));
		mockMvc.perform(get("/api/v1/lessons").with(a.session()))
			.andExpect(jsonPath("$.items[0].practiceBestPercent").value(85));
		assertThat(nextReviews(a)).as("luyện tập không đổi lịch ôn").isEqualTo(reviewBefore);
	}

	/** Q63: bộ dưới 20 câu đúng hết vẫn không đánh dấu Đã học. */
	@Test
	void shortSetDoesNotMarkTheLessonDone() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));
		String body = mockMvc.perform(a.json(post("/api/v1/lessons/20/practice"), "{\"count\": 10}"))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		int seed = JsonPath.read(body, "$.seed");
		List<Map<String, Object>> answers = new ArrayList<>();
		for (int index = 0; index < 10; index++) {
			String result = mockMvc
				.perform(a.json(post("/api/v1/lessons/20/practice/check"),
						"{\"seed\": %d, \"count\": 10, \"index\": %d}".formatted(seed, index)))
				.andReturn()
				.getResponse()
				.getContentAsString();
			Integer choice = JsonPath.read(result, "$.answer");
			Map<String, Object> answer = new LinkedHashMap<>();
			answer.put("index", index);
			if (choice != null) {
				answer.put("choice", choice);
			}
			else {
				answer.put("answer", JsonPath.<String>read(result, "$.answerText"));
			}
			answers.add(answer);
		}
		Map<String, Object> finish = Map.of("seed", seed, "count", 10, "answers", answers);
		mockMvc.perform(a.json(post("/api/v1/lessons/20/practice/finish"), JSON.writeValueAsString(finish)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.percent").value(100))
			.andExpect(jsonPath("$.passed").value(false))
			.andExpect(jsonPath("$.status").value("IN_PROGRESS"));
		mockMvc.perform(a.json(post("/api/v1/lessons/20/practice/finish"),
				"{\"seed\": 1, \"count\": 121, \"answers\": []}")).andExpect(status().isBadRequest());
	}

	@Test
	void sessionWithTooFewWordsGivesTypedQuestionsOnly() throws Exception {
		importFile(a, """
				{"format": "vocasmart-import", "version": 1, "session": 2,
				 "topics": [{"name": "Gia đình", "words": [
				   {"term": "mother", "meaning": "mẹ"}, {"term": "father", "meaning": "bố"}]}]}""");

		mockMvc.perform(a.json(post("/api/v1/lessons/2/practice"), "{}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.count").value(20))
			.andExpect(jsonPath("$.wordCount").value(2))
			.andExpect(jsonPath("$.questions.length()").value(4))
			.andExpect(jsonPath("$.questions[*].type", everyItem(in(List.of("SPELL", "DICTATION")))));
	}

	@Test
	void questionOutsideTheSetIsNotFoundAndCountIsValidated() throws Exception {
		importFile(a, file("mistral-session20-v3-topics.json"));

		mockMvc
			.perform(a.json(post("/api/v1/lessons/20/practice/check"),
					"{\"seed\": 5, \"count\": 3, \"index\": 7, \"choice\": 0}"))
			.andExpect(status().isNotFound());
		mockMvc.perform(a.json(post("/api/v1/lessons/20/practice"), "{\"count\": 121}"))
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

	private String importFile(Account account, String content) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("content", content);
		body.put("options", Map.of());
		return mockMvc.perform(account.json(post("/api/v1/imports"), JSON.writeValueAsString(body)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	private int count(String sql, Account account) {
		return jdbc.queryForObject(sql, Integer.class, account.id());
	}

	private static String file(String name) throws IOException {
		try (InputStream in = PracticeIT.class.getResourceAsStream("/import/" + name)) {
			assertThat(in).as(name).isNotNull();
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private String lessonStatus(Account account, int session) {
		return jdbc.queryForObject("select status from lesson where user_id = ? and session_number = ?", String.class,
				account.id(), session);
	}

	private String nextReviews(Account account) {
		return String.valueOf(jdbc.queryForList("select box, next_review_at from word where user_id = ? order by id",
				account.id()));
	}

}
