package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.it.TestAccounts.Account;
import com.vocasmart.vocabulary.CategoryService;
import com.vocasmart.vocabulary.dto.CategoryRequest;

/** API danh mục: CRUD, trạng thái suy ra (kiến trúc mục 4.5), hạn mức 100, cách ly A/B. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CategoryIT {

	private static final String BASE = "/api/v1/categories";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	CategoryService categoryService;

	private Account a;

	private Account b;

	@BeforeEach
	void setUp() throws Exception {
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
	}

	@Test
	void createReturnsSummaryAndTrimsInput() throws Exception {
		mockMvc.perform(a.json(post(BASE), """
				{"name": "  Du lịch  ", "description": "   "}"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").isString())
			.andExpect(jsonPath("$.name").value("Du lịch"))
			.andExpect(jsonPath("$.description").doesNotExist())
			.andExpect(jsonPath("$.wordCount").value(0))
			.andExpect(jsonPath("$.masteredPercent").value(0))
			.andExpect(jsonPath("$.mastered").value(false))
			.andExpect(jsonPath("$.completedToday").value(false));
	}

	@Test
	void duplicateNameIgnoringCaseIsRejected() throws Exception {
		create(a, "Công việc");
		mockMvc.perform(a.json(post(BASE), """
				{"name": "CÔNG VIỆC"}"""))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CATEGORY_NAME_DUPLICATED"));
		// Người khác dùng cùng tên thì được.
		mockMvc.perform(b.json(post(BASE), """
				{"name": "Công việc"}""")).andExpect(status().isCreated());
	}

	@Test
	void invalidInputReturnsFieldErrors() throws Exception {
		mockMvc.perform(a.json(post(BASE), """
				{"name": "   ", "description": "%s"}""".formatted("x".repeat(201))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.name").value("NotBlank"))
			.andExpect(jsonPath("$.errors.description").value("Size"));
		mockMvc.perform(a.json(post(BASE), """
				{"name": "%s"}""".formatted("x".repeat(61))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.name").value("Size"));
		mockMvc.perform(get(BASE).param("filter", "LA").with(a.session()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.filter").value("TypeMismatch"));
		mockMvc.perform(get(BASE + "/khong-phai-uuid").with(a.session())).andExpect(status().isNotFound());
	}

	@Test
	void listComputesStatusesAndFilters() throws Exception {
		Instant now = Instant.now();
		UUID empty = create(a, "Trống");
		UUID mastered = create(a, "Đã thuộc");
		word(a, mastered, "apple", 3, now.plus(Duration.ofDays(3)), now);
		word(a, mastered, "banana", 5, now.plus(Duration.ofDays(10)), null);
		UUID due = create(a, "Cần ôn");
		word(a, due, "cat", 0, now.minus(Duration.ofHours(1)), null);
		word(a, due, "dog", 3, now.plus(Duration.ofDays(2)), null);
		word(a, due, "egg", 1, now.plus(Duration.ofDays(1)), null);

		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.counts.all").value(3))
			.andExpect(jsonPath("$.counts.dueToday").value(1))
			.andExpect(jsonPath("$.counts.mastered").value(1))
			.andExpect(jsonPath("$.items.length()").value(3))
			// Mới nhất trước.
			.andExpect(jsonPath("$.items[0].id").value(due.toString()))
			.andExpect(jsonPath("$.items[0].wordCount").value(3))
			.andExpect(jsonPath("$.items[0].dueCount").value(1))
			.andExpect(jsonPath("$.items[0].masteredCount").value(1))
			.andExpect(jsonPath("$.items[0].masteredPercent").value(33))
			.andExpect(jsonPath("$.items[0].mastered").value(false))
			.andExpect(jsonPath("$.items[1].id").value(mastered.toString()))
			.andExpect(jsonPath("$.items[1].masteredPercent").value(100))
			.andExpect(jsonPath("$.items[1].mastered").value(true))
			.andExpect(jsonPath("$.items[1].completedToday").value(true))
			.andExpect(jsonPath("$.items[2].id").value(empty.toString()))
			.andExpect(jsonPath("$.items[2].mastered").value(false));

		mockMvc.perform(get(BASE).param("filter", "DUE_TODAY").with(a.session()))
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].id").value(due.toString()))
			.andExpect(jsonPath("$.counts.all").value(3));
		mockMvc.perform(get(BASE).param("filter", "MASTERED").with(a.session()))
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].id").value(mastered.toString()));

		mockMvc.perform(get(BASE + "/options").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(3))
			.andExpect(jsonPath("$[0].name").value("Cần ôn"))
			.andExpect(jsonPath("$[0].wordCount").value(3))
			.andExpect(jsonPath("$[0].dueCount").value(1));

		// B không thấy gì của A.
		mockMvc.perform(get(BASE).with(b.session()))
			.andExpect(jsonPath("$.counts.all").value(0))
			.andExpect(jsonPath("$.items.length()").value(0));
	}

	@Test
	void updateChangesNameAndRejectsDuplicate() throws Exception {
		UUID id = create(a, "Cũ");
		create(a, "Khác");
		mockMvc.perform(a.json(put(BASE + "/" + id), """
				{"name": "Mới", "description": "Mô tả"}"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Mới"))
			.andExpect(jsonPath("$.description").value("Mô tả"));
		// Giữ nguyên tên của chính nó (đổi hoa thường) vẫn được.
		mockMvc.perform(a.json(put(BASE + "/" + id), """
				{"name": "MỚI"}""")).andExpect(status().isOk());
		mockMvc.perform(a.json(put(BASE + "/" + id), """
				{"name": "khác"}"""))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CATEGORY_NAME_DUPLICATED"));
	}

	@Test
	void deleteRemovesWordsAndReportsCount() throws Exception {
		UUID id = create(a, "Xóa");
		Instant now = Instant.now();
		word(a, id, "one", 0, now, null);
		word(a, id, "two", 0, now, null);
		mockMvc.perform(delete(BASE + "/" + id).with(a.sessionWithCsrf()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.deletedWords").value(2));
		assertThat(jdbc.queryForObject("select count(*) from word where category_id = ?", Long.class, id)).isZero();
		mockMvc.perform(get(BASE + "/" + id).with(a.session())).andExpect(status().isNotFound());
	}

	@Test
	void otherUsersCategoryIsNotFound() throws Exception {
		UUID id = create(a, "Riêng của A");
		mockMvc.perform(get(BASE + "/" + id).with(b.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(b.json(put(BASE + "/" + id), """
				{"name": "Chiếm"}""")).andExpect(status().isNotFound());
		mockMvc.perform(delete(BASE + "/" + id).with(b.sessionWithCsrf())).andExpect(status().isNotFound());
		assertThat(jdbc.queryForObject("select name from category where id = ?", String.class, id))
			.isEqualTo("Riêng của A");
	}

	@Test
	void anonymousRequestIsUnauthenticated() throws Exception {
		mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());
	}

	@Test
	void hundredFirstCategoryIsRejectedWithLimit() throws Exception {
		insertCategories(a, CategoryService.MAX_CATEGORIES);
		mockMvc.perform(a.json(post(BASE), """
				{"name": "Thứ 101"}"""))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("LIMIT_EXCEEDED"))
			.andExpect(jsonPath("$.limit").value(CategoryService.MAX_CATEGORIES));
	}

	@Test
	void parallelCreatesCannotExceedLimit() throws Exception {
		insertCategories(a, CategoryService.MAX_CATEGORIES - 1);
		int threads = 4;
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			List<Future<String>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				String name = "Song song " + i;
				Callable<String> task = () -> {
					start.await();
					try {
						categoryService.create(a.id(), new CategoryRequest(name, null));
						return "OK";
					}
					catch (ApiException ex) {
						return ex.code().name();
					}
				};
				results.add(pool.submit(task));
			}
			start.countDown();
			List<String> outcomes = new ArrayList<>();
			for (Future<String> result : results) {
				outcomes.add(result.get());
			}
			assertThat(outcomes).containsOnlyOnce("OK");
			assertThat(outcomes).filteredOn(ErrorCode.LIMIT_EXCEEDED.name()::equals).hasSize(threads - 1);
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(jdbc.queryForObject("select count(*) from category where user_id = ?", Long.class, a.id()))
			.isEqualTo(CategoryService.MAX_CATEGORIES);
	}

	private UUID create(Account account, String name) throws Exception {
		String body = mockMvc.perform(account.json(post(BASE), """
				{"name": "%s"}""".formatted(name)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private void word(Account account, UUID categoryId, String term, int box, Instant nextReview,
			Instant lastReviewed) {
		jdbc.update("""
				insert into word (user_id, category_id, term, meaning_text, box, next_review_at, last_reviewed_at)
				values (?, ?, ?, 'nghĩa', ?, ?, ?)""", account.id(), categoryId, term, box, Timestamp.from(nextReview),
				lastReviewed == null ? null : Timestamp.from(lastReviewed));
	}

	private void insertCategories(Account account, int count) {
		jdbc.update("""
				insert into category (user_id, name)
				select ?, 'Danh mục ' || g from generate_series(1, ?) g""", account.id(), count);
	}

}
