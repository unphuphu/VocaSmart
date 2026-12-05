package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.grammar.GrammarService;
import com.vocasmart.it.TestAccounts.Account;

/**
 * API ngữ pháp (PRD 4.5, kiến trúc mục 5.2): 12 thì chỉ xem, cấu trúc cá nhân, trạng thái học riêng từng người, hạn
 * mức 200, cách ly A/B, CSRF.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GrammarIT {

	private static final String BASE = "/api/v1/grammar";

	private static final String PRESENT_SIMPLE = "00000000-0000-4000-a000-000000000001";

	private static final String PRESENT_CONTINUOUS = "00000000-0000-4000-a000-000000000002";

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
	void newUserSeesTwelveTensesAndNoStructures() throws Exception {
		mockMvc.perform(get(BASE).param("kind", "TENSE").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.counts.tenses").value(12))
			.andExpect(jsonPath("$.counts.structures").value(0))
			.andExpect(jsonPath("$.items.length()").value(12))
			.andExpect(jsonPath("$.items[*].status").value(everyItem(is("NOT_STARTED"))))
			.andExpect(jsonPath("$.items[*].kind").value(everyItem(is("TENSE"))))
			// Theo sort_order.
			.andExpect(jsonPath("$.items[0].id").value(PRESENT_SIMPLE))
			.andExpect(jsonPath("$.items[0].titleVi").value("Hiện tại đơn"))
			.andExpect(jsonPath("$.items[0].titleEn").value("Present Simple"))
			.andExpect(jsonPath("$.items[0].title").value("Hiện tại đơn (Present Simple)"))
			.andExpect(jsonPath("$.items[0].formula").value("S + V(s/es) + O"))
			.andExpect(jsonPath("$.items[0].exampleEn").value("She reviews new words every morning."))
			.andExpect(jsonPath("$.items[0].exampleVi").value("Cô ấy ôn từ mới mỗi buổi sáng."))
			// Bài học chi tiết dài nên danh sách không trả.
			.andExpect(jsonPath("$.items[*].details").value(everyItem(nullValue())))
			.andExpect(jsonPath("$.items[1].id").value(PRESENT_CONTINUOUS));
		// Không truyền kind ⇒ tab thì.
		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(12));
		mockMvc.perform(get(BASE).param("kind", "CUSTOM").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(0))
			.andExpect(jsonPath("$.counts.tenses").value(12))
			.andExpect(jsonPath("$.counts.structures").value(0));
		mockMvc.perform(get(BASE + "/" + PRESENT_SIMPLE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.kind").value("TENSE"))
			.andExpect(jsonPath("$.status").value("NOT_STARTED"))
			.andExpect(jsonPath("$.exampleVi").value("Cô ấy ôn từ mới mỗi buổi sáng."))
			.andExpect(jsonPath("$.details").value(startsWith("## Định nghĩa")));
	}

	@Test
	void createTrimsInputAndSplitsTitleAndExample() throws Exception {
		String body = mockMvc.perform(a.json(post(BASE), """
				{"title": "  Câu điều kiện loại 2 (Second Conditional)  ",
				 "formula": " If + S + V2/ed, S + would/could + V-inf ",
				 "description": "  Giả định trái với hiện tại.  ",
				 "example": "  If I were you, I would study harder.\\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)  ",
				 "status": "REVIEWING"}"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isString())
			.andExpect(jsonPath("$.kind").value("CUSTOM"))
			.andExpect(jsonPath("$.title").value("Câu điều kiện loại 2 (Second Conditional)"))
			.andExpect(jsonPath("$.titleVi").value("Câu điều kiện loại 2"))
			.andExpect(jsonPath("$.titleEn").value("Second Conditional"))
			.andExpect(jsonPath("$.formula").value("If + S + V2/ed, S + would/could + V-inf"))
			.andExpect(jsonPath("$.description").value("Giả định trái với hiện tại."))
			.andExpect(jsonPath("$.example")
				.value("If I were you, I would study harder.\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)"))
			.andExpect(jsonPath("$.exampleEn").value("If I were you, I would study harder."))
			.andExpect(jsonPath("$.exampleVi").value("Nếu tôi là bạn, tôi sẽ học chăm hơn."))
			.andExpect(jsonPath("$.status").value("REVIEWING"))
			.andReturn()
			.getResponse()
			.getContentAsString();
		UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
		assertThat(jdbc.queryForObject("select owner_user_id from grammar_topic where id = ?", UUID.class, id))
			.isEqualTo(a.id());

		// Không ngoặc, ví dụ một dòng, không gửi status ⇒ titleEn/exampleVi null, NOT_STARTED.
		UUID plain = create(a, "Câu bị động");
		mockMvc.perform(get(BASE + "/" + plain).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.titleVi").value("Câu bị động"))
			.andExpect(jsonPath("$.titleEn").doesNotExist())
			.andExpect(jsonPath("$.exampleEn").value("Example sentence."))
			.andExpect(jsonPath("$.exampleVi").doesNotExist())
			.andExpect(jsonPath("$.details").doesNotExist())
			.andExpect(jsonPath("$.status").value("NOT_STARTED"));

		mockMvc.perform(get(BASE).param("kind", "CUSTOM").with(a.session()))
			.andExpect(jsonPath("$.counts.structures").value(2))
			.andExpect(jsonPath("$.counts.tenses").value(12))
			.andExpect(jsonPath("$.items.length()").value(2))
			// Mới nhất trước.
			.andExpect(jsonPath("$.items[0].id").value(plain.toString()))
			.andExpect(jsonPath("$.items[1].id").value(id.toString()))
			.andExpect(jsonPath("$.items[1].status").value("REVIEWING"));
		// Tab thì không lẫn cấu trúc cá nhân.
		mockMvc.perform(get(BASE).param("kind", "TENSE").with(a.session()))
			.andExpect(jsonPath("$.items.length()").value(12));
	}

	@Test
	void progressIsStoredPerUser() throws Exception {
		progress(a, PRESENT_SIMPLE, "REVIEWING").andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(PRESENT_SIMPLE))
			.andExpect(jsonPath("$.status").value("REVIEWING"));
		progress(a, PRESENT_CONTINUOUS, "LEARNED").andExpect(status().isOk());
		progress(b, PRESENT_SIMPLE, "LEARNED").andExpect(status().isOk());

		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(jsonPath("$.items[0].status").value("REVIEWING"))
			.andExpect(jsonPath("$.items[1].status").value("LEARNED"))
			.andExpect(jsonPath("$.items[2].status").value("NOT_STARTED"));
		mockMvc.perform(get(BASE).with(b.session()))
			.andExpect(jsonPath("$.items[0].status").value("LEARNED"))
			.andExpect(jsonPath("$.items[1].status").value("NOT_STARTED"));
		mockMvc.perform(get(BASE + "/" + PRESENT_SIMPLE).with(a.session()))
			.andExpect(jsonPath("$.status").value("REVIEWING"));

		// Đổi lại nhiều lần vẫn một dòng.
		progress(a, PRESENT_SIMPLE, "NOT_STARTED").andExpect(jsonPath("$.status").value("NOT_STARTED"));
		assertThat(jdbc.queryForObject("select count(*) from grammar_progress where user_id = ? and topic_id = ?",
				Long.class, a.id(), UUID.fromString(PRESENT_SIMPLE)))
			.isEqualTo(1);
		mockMvc.perform(get(BASE + "/" + PRESENT_SIMPLE).with(b.session()))
			.andExpect(jsonPath("$.status").value("LEARNED"));

		// Trạng thái cấu trúc cá nhân cũng lưu được.
		UUID own = create(a, "Mệnh đề quan hệ (Relative Clauses)");
		progress(a, own.toString(), "LEARNED").andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("LEARNED"));
	}

	@Test
	void otherUsersStructureIsNotFound() throws Exception {
		UUID id = create(b, "Riêng của B");
		mockMvc.perform(get(BASE + "/" + id).with(a.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(a.json(put(BASE + "/" + id), validBody("Chiếm"))).andExpect(status().isNotFound());
		mockMvc.perform(delete(BASE + "/" + id).with(a.sessionWithCsrf())).andExpect(status().isNotFound());
		progress(a, id.toString(), "LEARNED").andExpect(status().isNotFound());
		mockMvc.perform(get(BASE).param("kind", "CUSTOM").with(a.session()))
			.andExpect(jsonPath("$.items.length()").value(0))
			.andExpect(jsonPath("$.counts.structures").value(0));

		assertThat(jdbc.queryForObject("select title_vi from grammar_topic where id = ?", String.class, id))
			.isEqualTo("Riêng của B");
		assertThat(jdbc.queryForObject("select count(*) from grammar_progress where topic_id = ?", Long.class, id))
			.isZero();

		UUID missing = UUID.randomUUID();
		mockMvc.perform(get(BASE + "/" + missing).with(a.session())).andExpect(status().isNotFound());
		mockMvc.perform(a.json(put(BASE + "/" + missing), validBody("X"))).andExpect(status().isNotFound());
		progress(a, missing.toString(), "LEARNED").andExpect(status().isNotFound());
		mockMvc.perform(get(BASE + "/khong-phai-uuid").with(a.session())).andExpect(status().isNotFound());
	}

	@Test
	void tensesAreReadOnly() throws Exception {
		mockMvc.perform(a.json(put(BASE + "/" + PRESENT_SIMPLE), validBody("Sửa thì")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("GRAMMAR_READONLY"));
		mockMvc.perform(delete(BASE + "/" + PRESENT_SIMPLE).with(a.sessionWithCsrf()))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("GRAMMAR_READONLY"));
		assertThat(jdbc.queryForObject("select title_vi from grammar_topic where id = ?", String.class,
				UUID.fromString(PRESENT_SIMPLE)))
			.isEqualTo("Hiện tại đơn");
		mockMvc.perform(get(BASE).with(a.session())).andExpect(jsonPath("$.counts.tenses").value(12));
	}

	@Test
	void updateAndDeleteOwnStructure() throws Exception {
		UUID id = create(a, "Cũ");
		progress(a, id.toString(), "REVIEWING").andExpect(status().isOk());

		// Không gửi status ⇒ giữ trạng thái học.
		mockMvc.perform(a.json(put(BASE + "/" + id), """
				{"title": "Câu bị động (Passive Voice)", "formula": "S + be + V3/ed",
				 "description": "Nhấn mạnh hành động.", "example": "The book was written.\\n(Cuốn sách đã được viết.)"}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("Câu bị động (Passive Voice)"))
			.andExpect(jsonPath("$.titleVi").value("Câu bị động"))
			.andExpect(jsonPath("$.titleEn").value("Passive Voice"))
			.andExpect(jsonPath("$.formula").value("S + be + V3/ed"))
			.andExpect(jsonPath("$.exampleVi").value("Cuốn sách đã được viết."))
			.andExpect(jsonPath("$.status").value("REVIEWING"));
		// Gửi status ⇒ đổi trạng thái học.
		mockMvc.perform(a.json(put(BASE + "/" + id), validBody("Câu bị động", "LEARNED")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("LEARNED"));

		mockMvc.perform(delete(BASE + "/" + id).with(a.sessionWithCsrf())).andExpect(status().isNoContent());
		mockMvc.perform(get(BASE + "/" + id).with(a.session())).andExpect(status().isNotFound());
		assertThat(jdbc.queryForObject("select count(*) from grammar_progress where topic_id = ?", Long.class, id))
			.isZero();
		mockMvc.perform(get(BASE).param("kind", "CUSTOM").with(a.session()))
			.andExpect(jsonPath("$.counts.structures").value(0));
	}

	@Test
	void twoHundredFirstStructureIsRejectedWithLimit() throws Exception {
		jdbc.update("""
				insert into grammar_topic (kind, owner_user_id, title_vi, formula, description, example)
				select 'CUSTOM', ?, 'Cấu trúc ' || g, 'f', 'd', 'e' from generate_series(1, ?) g""", a.id(),
				GrammarService.MAX_STRUCTURES);
		mockMvc.perform(a.json(post(BASE), validBody("Thứ 201")))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("LIMIT_EXCEEDED"))
			.andExpect(jsonPath("$.limit").value(200));
		mockMvc.perform(get(BASE).param("kind", "CUSTOM").with(a.session()))
			.andExpect(jsonPath("$.counts.structures").value(200))
			.andExpect(jsonPath("$.items.length()").value(200));
		// Hạn mức tính riêng từng người.
		mockMvc.perform(b.json(post(BASE), validBody("Của B"))).andExpect(status().isCreated());
	}

	@Test
	void invalidInputReturnsFieldErrors() throws Exception {
		mockMvc.perform(a.json(post(BASE), """
				{"title": "   ", "formula": "", "description": " \\n ", "example": null}"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.title").value("NotBlank"))
			.andExpect(jsonPath("$.errors.formula").value("NotBlank"))
			.andExpect(jsonPath("$.errors.description").value("NotBlank"))
			.andExpect(jsonPath("$.errors.example").value("NotBlank"));
		mockMvc.perform(a.json(post(BASE), body("x".repeat(121), "x".repeat(201), "x", "x")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.title").value("Size"))
			.andExpect(jsonPath("$.errors.formula").value("Size"))
			.andExpect(jsonPath("$.errors.description").doesNotExist())
			.andExpect(jsonPath("$.errors.example").doesNotExist());
		// Đúng giới hạn sau khi cắt khoảng trắng thì hợp lệ; mô tả và ví dụ không giới hạn độ dài (Q47).
		String longDescription = "d".repeat(20_000);
		String longExample = "e".repeat(20_000);
		String created = mockMvc.perform(a.json(post(BASE),
				body("  " + "t".repeat(120) + "  ", " " + "f".repeat(200) + " ", longDescription, longExample)))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		UUID longId = UUID.fromString(JsonPath.read(created, "$.id"));
		assertThat(jdbc.queryForObject("select description from grammar_topic where id = ?", String.class, longId))
			.isEqualTo(longDescription);
		assertThat(jdbc.queryForObject("select example from grammar_topic where id = ?", String.class, longId))
			.isEqualTo(longExample);
		mockMvc.perform(a.json(post(BASE), """
				{"title": "A", "formula": "B", "description": "C", "example": "D", "status": "MASTERED"}"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		UUID id = create(a, "Sửa sai");
		mockMvc.perform(a.json(put(BASE + "/" + id), body(" ", "B", "C", "D")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.title").value("NotBlank"));
		mockMvc.perform(a.json(put(BASE + "/" + id + "/progress"), "{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.status").value("NotNull"));
		progress(a, PRESENT_SIMPLE, "DONE").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		mockMvc.perform(get(BASE).param("kind", "OTHER").with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.kind").value("TypeMismatch"));
	}

	@Test
	void structureLessonIsOptionalUnlimitedAndClearable() throws Exception {
		String lesson = "## Cách dùng\n- Ý một\n> It was done.\n= Nó đã được làm.\n" + "x".repeat(20_000);
		// Trong JSON, xuống dòng viết thành \n.
		String created = mockMvc.perform(a.json(post(BASE), """
				{"title": "Câu bị động (Passive Voice)", "formula": "S + be + V3", "description": "Mô tả",
				 "example": "It was done.", "details": "  %s  "}""".formatted(lesson.replace("\n", "\\n"))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.details").value(lesson))
			.andReturn().getResponse().getContentAsString();
		UUID id = UUID.fromString(JsonPath.read(created, "$.id"));
		mockMvc.perform(get(BASE + "/" + id).with(a.session()))
			.andExpect(jsonPath("$.details").value(lesson));
		// Danh sách không trả bài học; người khác không đọc được.
		mockMvc.perform(get(BASE).param("kind", "CUSTOM").with(a.session()))
			.andExpect(jsonPath("$.items[*].details").value(everyItem(nullValue())));
		mockMvc.perform(get(BASE + "/" + id).with(b.session())).andExpect(status().isNotFound());

		// Sửa không gửi details hoặc gửi chuỗi trống ⇒ xóa bài học.
		mockMvc.perform(a.json(put(BASE + "/" + id), """
				{"title": "Câu bị động", "formula": "S + be + V3", "description": "Mô tả", "example": "It was done.",
				 "details": "   "}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.details").doesNotExist());
		assertThat(jdbc.queryForObject("select details from grammar_topic where id = ?", String.class, id)).isNull();
	}

	@Test
	void mutationsWithoutCsrfAreRejected() throws Exception {
		UUID id = create(a, "Có CSRF");
		mockMvc.perform(post(BASE).with(a.session()).contentType(MediaType.APPLICATION_JSON).content(validBody("Không")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
		mockMvc.perform(put(BASE + "/" + id).with(a.session())
			.contentType(MediaType.APPLICATION_JSON)
			.content(validBody("Không")))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
		mockMvc.perform(delete(BASE + "/" + id).with(a.session()))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
		mockMvc.perform(put(BASE + "/" + PRESENT_SIMPLE + "/progress").with(a.session())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"status": "LEARNED"}"""))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));

		assertThat(jdbc.queryForObject("select count(*) from grammar_topic where owner_user_id = ?", Long.class,
				a.id()))
			.isEqualTo(1);
		assertThat(jdbc.queryForObject("select title_vi from grammar_topic where id = ?", String.class, id))
			.isEqualTo("Có CSRF");
		assertThat(jdbc.queryForObject("select count(*) from grammar_progress where user_id = ?", Long.class, a.id()))
			.isZero();
	}

	@Test
	void anonymousRequestIsUnauthenticated() throws Exception {
		mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());
		mockMvc.perform(get(BASE + "/" + PRESENT_SIMPLE)).andExpect(status().isUnauthorized());
	}

	private UUID create(Account account, String title) throws Exception {
		String body = mockMvc.perform(account.json(post(BASE), validBody(title)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private ResultActions progress(Account account, String id, String status)
			throws Exception {
		return mockMvc.perform(account.json(put(BASE + "/" + id + "/progress"), """
				{"status": "%s"}""".formatted(status)));
	}

	private static String validBody(String title) {
		return body(title, "S + V", "Mô tả.", "Example sentence.");
	}

	private static String validBody(String title, String status) {
		return """
				{"title": "%s", "formula": "S + V", "description": "Mô tả.", "example": "Example sentence.",
				 "status": "%s"}""".formatted(title, status);
	}

	private static String body(String title, String formula, String description, String example) {
		return """
				{"title": "%s", "formula": "%s", "description": "%s", "example": "%s"}""".formatted(title, formula,
				description, example);
	}

}
