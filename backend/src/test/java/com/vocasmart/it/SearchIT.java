package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;

/**
 * Tìm kiếm toàn cục (PRD 4.9, kiến trúc mục 5.6): không phân biệt hoa thường/dấu, khớp đầu chuỗi trước, tối đa 10 kết
 * quả, chỉ dữ liệu của người gọi, giới hạn 2–50 ký tự.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SearchIT {

	private static final String BASE = "/api/v1/search";

	private static final String PRESENT_PERFECT = "00000000-0000-4000-a000-000000000003";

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
	void findsVietnameseWordWithoutAccentsAndMatchesMeaning() throws Exception {
		UUID category = category(a, "IELTS");
		UUID word = word(a, category, "Kiên cường", "resilient, bền bỉ");

		mockMvc.perform(get(BASE).param("q", "kien cuong").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items", hasSize(1)))
			.andExpect(jsonPath("$.items[0].type").value("WORD"))
			.andExpect(jsonPath("$.items[0].id").value(word.toString()))
			.andExpect(jsonPath("$.items[0].title").value("Kiên cường"))
			.andExpect(jsonPath("$.items[0].subtitle").value("resilient, bền bỉ"))
			.andExpect(jsonPath("$.items[0].categoryId").value(category.toString()));

		// Tìm theo nghĩa cũng được, và không phân biệt hoa thường.
		mockMvc.perform(get(BASE).param("q", "RESILIENT").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].id").value(word.toString()));
	}

	@Test
	void doesNotReturnAnotherUsersWords() throws Exception {
		UUID wordA = word(a, category(a, "Của A"), "Kiên cường", "resilient");
		word(b, category(b, "Của B"), "Kiên cường", "resilient");

		mockMvc.perform(get(BASE).param("q", "kien cuong").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items", hasSize(1)))
			.andExpect(jsonPath("$.items[0].id").value(wordA.toString()));
	}

	@Test
	void findsSystemTensesAndOwnStructuresButNotAnotherUsersStructures() throws Exception {
		mockMvc.perform(get(BASE).param("q", "present perfect").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].type").value("TENSE"))
			.andExpect(jsonPath("$.items[0].id").value(PRESENT_PERFECT))
			.andExpect(jsonPath("$.items[0].title").value("Present Perfect"))
			.andExpect(jsonPath("$.items[0].subtitle").value("Hiện tại hoàn thành"));

		UUID own = structure(a, "Câu điều kiện loại 2 (Second Conditional)");
		mockMvc.perform(get(BASE).param("q", "dieu kien").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].type").value("STRUCTURE"))
			.andExpect(jsonPath("$.items[0].id").value(own.toString()))
			.andExpect(jsonPath("$.items[0].title").value("Second Conditional"))
			.andExpect(jsonPath("$.items[0].subtitle").value("Câu điều kiện loại 2"));

		UUID foreign = structure(b, "Mệnh đề quan hệ (Relative Clauses)");
		String body = mockMvc.perform(get(BASE).param("q", "relative").with(a.session()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(body).doesNotContain(foreign.toString());
	}

	@Test
	void putsPrefixMatchesFirst() throws Exception {
		UUID category = category(a, "Từ vựng");
		word(a, category, "chair", "ghế");
		UUID airport = word(a, category, "airport", "sân bay");

		mockMvc.perform(get(BASE).param("q", "air").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].id").value(airport.toString()));
	}

	@Test
	void returnsAtMostTenResults() throws Exception {
		UUID category = category(a, "Từ vựng");
		for (int i = 0; i < 12; i++) {
			word(a, category, "air" + i, "nghĩa " + i);
		}

		mockMvc.perform(get(BASE).param("q", "air").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items", hasSize(10)));
	}

	@Test
	void treatsLikeWildcardsAsLiteralCharacters() throws Exception {
		UUID category = category(a, "Từ vựng");
		UUID percent = word(a, category, "100%", "phần trăm");
		word(a, category, "abc", "chữ");

		mockMvc.perform(get(BASE).param("q", "100%").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items", hasSize(1)))
			.andExpect(jsonPath("$.items[0].id").value(percent.toString()));
	}

	@Test
	void rejectsQueryOutsideTwoToFiftyCharacters() throws Exception {
		mockMvc.perform(get(BASE).param("q", "a").with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.q").value("Size"));

		mockMvc.perform(get(BASE).param("q", "a".repeat(51)).with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.q").value("Size"));

		mockMvc.perform(get(BASE).param("q", "   ").with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.q").value("Size"));

		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.q").value("Missing"));
	}

	@Test
	void anonymousRequestIsUnauthenticated() throws Exception {
		mockMvc.perform(get(BASE).param("q", "air"))
			.andExpect(status().isUnauthorized());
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

	private UUID word(Account account, UUID categoryId, String term, String meaning) throws Exception {
		String body = mockMvc.perform(account.json(post("/api/v1/words"), """
				{"categoryId": "%s", "term": "%s", "meaning": "%s"}""".formatted(categoryId, term, meaning)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private UUID structure(Account account, String title) throws Exception {
		String body = mockMvc.perform(account.json(post("/api/v1/grammar"), """
				{"title": "%s", "formula": "S + V", "description": "Mô tả cấu trúc.",
				 "example": "Example sentence."}""".formatted(title)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

}
