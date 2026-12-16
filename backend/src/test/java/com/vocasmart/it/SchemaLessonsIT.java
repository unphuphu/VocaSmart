package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Migration V9 (PLAN Task 55, kiến trúc mục 4.4, Q60): bảng {@code lesson}, {@code lesson_tense}, {@code import_batch},
 * cột mới ở {@code word}, {@code grammar_topic}, {@code review_session}. Kiểm tra ràng buộc mà API Phase 9 dựa vào,
 * và việc xóa buổi hoặc lần nhập <b>không</b> xóa từ. Context khởi động với {@code ddl-auto=validate} nên entity
 * {@code Lesson}, {@code ImportBatch} và cột mới của {@code Word}, {@code GrammarTopic} khớp schema.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SchemaLessonsIT {

	private static final UUID PRESENT_SIMPLE = UUID.fromString("00000000-0000-4000-a000-000000000001");

	private static final String HASH = "a".repeat(64);

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void appliesV9() {
		List<String> versions = jdbc.queryForList(
				"select version from flyway_schema_history where success order by installed_rank", String.class);
		assertThat(versions).contains("9");
	}

	// ---------------------------------------------------------------- lesson

	@Test
	void lessonDefaultsToNotStarted() {
		UUID lesson = insertLesson(insertUser(), 20);
		assertThat(jdbc.queryForObject("select status from lesson where id = ?", String.class, lesson))
			.isEqualTo("NOT_STARTED");
	}

	@Test
	void oneLessonPerSessionNumberPerUser() {
		UUID user = insertUser();
		insertLesson(user, 20);
		assertThatThrownBy(() -> insertLesson(user, 20)).isInstanceOf(DataIntegrityViolationException.class);
		insertLesson(insertUser(), 20);
	}

	@Test
	void sessionNumberMustBeInRange() {
		UUID user = insertUser();
		assertThatThrownBy(() -> insertLesson(user, 0)).isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertLesson(user, 366)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void studiedToMustNotBeBeforeStudiedFrom() {
		UUID user = insertUser();
		assertThatThrownBy(() -> jdbc.update("""
				insert into lesson (user_id, session_number, title, studied_from, studied_to)
				values (?, 1, 'Giới thiệu bản thân', date '2026-10-05', date '2026-10-04')""", user))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void lessonStatusMustBeKnown() {
		UUID lesson = insertLesson(insertUser(), 3);
		assertThatThrownBy(() -> jdbc.update("update lesson set status = 'SKIPPED' where id = ?", lesson))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	// ---------------------------------------------------------------- word, import_batch

	@Test
	void deletingImportBatchKeepsWordsAndLesson() {
		UUID user = insertUser();
		UUID lesson = insertLesson(user, 20);
		UUID batch = insertBatch(user, lesson);
		UUID word = insertWord(user, insertCategory(user), lesson, batch);

		jdbc.update("delete from import_batch where id = ?", batch);

		assertThat(jdbc.queryForObject("select import_batch_id is null from word where id = ?", Boolean.class, word))
			.isTrue();
		assertThat(jdbc.queryForObject("select lesson_id from word where id = ?", UUID.class, word)).isEqualTo(lesson);
	}

	@Test
	void deletingLessonKeepsWordsAndBatch() {
		UUID user = insertUser();
		UUID lesson = insertLesson(user, 20);
		UUID batch = insertBatch(user, lesson);
		UUID word = insertWord(user, insertCategory(user), lesson, batch);

		jdbc.update("delete from lesson where id = ?", lesson);

		assertThat(jdbc.queryForObject("select lesson_id is null from word where id = ?", Boolean.class, word))
			.isTrue();
		assertThat(jdbc.queryForObject("select lesson_id is null from import_batch where id = ?", Boolean.class,
				batch))
			.isTrue();
	}

	@Test
	void wordCannotPointAtAnotherUsersLesson() {
		UUID owner = insertUser();
		UUID other = insertUser();
		UUID lessonOfOther = insertLesson(other, 1);
		assertThatThrownBy(() -> insertWord(owner, insertCategory(owner), lessonOfOther, null))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void deletingUserDeletesLessonsAndBatches() {
		UUID user = insertUser();
		UUID lesson = insertLesson(user, 1);
		insertBatch(user, lesson);

		jdbc.update("delete from app_user where id = ?", user);

		assertThat(jdbc.queryForObject("select count(*) from lesson where user_id = ?", Integer.class, user))
			.isZero();
		assertThat(jdbc.queryForObject("select count(*) from import_batch where user_id = ?", Integer.class, user))
			.isZero();
	}

	// ---------------------------------------------------------------- grammar_topic, lesson_tense

	@Test
	void systemTenseCannotBelongToLesson() {
		UUID lesson = insertLesson(insertUser(), 1);
		assertThatThrownBy(
				() -> jdbc.update("update grammar_topic set lesson_id = ? where id = ?", lesson, PRESENT_SIMPLE))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void customTopicCanBelongToLesson() {
		UUID user = insertUser();
		UUID lesson = insertLesson(user, 20);
		UUID batch = insertBatch(user, lesson);
		UUID topic = jdbc.queryForObject("""
				insert into grammar_topic (kind, owner_user_id, title_vi, formula, description, example,
				                           lesson_id, import_batch_id)
				values ('CUSTOM', ?, 'Động từ sai khiến (Causative Verbs)', 'make + O + V', 'Mô tả', 'Ví dụ', ?, ?)
				returning id""", UUID.class, user, lesson, batch);

		jdbc.update("delete from lesson where id = ?", lesson);

		assertThat(jdbc.queryForObject("select lesson_id is null from grammar_topic where id = ?", Boolean.class,
				topic))
			.isTrue();
	}

	@Test
	void lessonLinksToSystemTenseAndLinkGoesWithLesson() {
		UUID lesson = insertLesson(insertUser(), 1);
		jdbc.update("insert into lesson_tense (lesson_id, topic_id) values (?, ?)", lesson, PRESENT_SIMPLE);
		assertThatThrownBy(
				() -> jdbc.update("insert into lesson_tense (lesson_id, topic_id) values (?, ?)", lesson,
						PRESENT_SIMPLE))
			.isInstanceOf(DataIntegrityViolationException.class);

		jdbc.update("delete from lesson where id = ?", lesson);

		assertThat(jdbc.queryForObject("select count(*) from lesson_tense where lesson_id = ?", Integer.class,
				lesson))
			.isZero();
	}

	// ---------------------------------------------------------------- review_session

	@Test
	void reviewSessionAcceptsLessonScope() {
		UUID user = insertUser();
		UUID lesson = insertLesson(user, 20);
		UUID session = jdbc.queryForObject("""
				insert into review_session (user_id, mode, scope, scope_lesson_id, started_at)
				values (?, 'FLASHCARD', 'LESSON', ?, now()) returning id""", UUID.class, user, lesson);

		jdbc.update("delete from lesson where id = ?", lesson);

		assertThat(jdbc.queryForObject("select scope_lesson_id is null from review_session where id = ?",
				Boolean.class, session))
			.isTrue();
	}

	// ---------------------------------------------------------------- helpers

	private UUID insertUser() {
		String username = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
		return jdbc.queryForObject("""
				insert into app_user (username, display_name, password_hash)
				values (?, 'Người dùng', 'hash') returning id""", UUID.class, username);
	}

	private UUID insertLesson(UUID user, int session) {
		return jdbc.queryForObject("""
				insert into lesson (user_id, session_number, title, studied_from, studied_to)
				values (?, ?, 'Máy tính & Internet · Bưu điện & gửi hàng', date '2026-11-26', date '2026-11-27')
				returning id""", UUID.class, user, session);
	}

	private UUID insertBatch(UUID user, UUID lesson) {
		return jdbc.queryForObject("""
				insert into import_batch (user_id, lesson_id, source, content_hash)
				values (?, ?, 'mistral', ?) returning id""", UUID.class, user, lesson, HASH);
	}

	private UUID insertCategory(UUID user) {
		return jdbc.queryForObject("insert into category (user_id, name) values (?, ?) returning id", UUID.class,
				user, "Máy tính " + UUID.randomUUID().toString().substring(0, 8));
	}

	private UUID insertWord(UUID user, UUID category, UUID lesson, UUID batch) {
		return jdbc.queryForObject("""
				insert into word (user_id, category_id, term, meaning_text, next_review_at, lesson_id, import_batch_id)
				values (?, ?, 'log in', 'đăng nhập', now(), ?, ?) returning id""", UUID.class, user, category, lesson,
				batch);
	}

}
