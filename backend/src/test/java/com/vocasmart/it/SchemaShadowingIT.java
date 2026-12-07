package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Migration bảng Shadowing (PLAN Task 37, kiến trúc mục 4.4): ràng buộc mà API và seed dựa vào, xóa tài khoản xóa
 * lượt luyện, và nâng cấp được database đang có dữ liệu v1.0. Context khởi động với {@code ddl-auto=validate} nên
 * entity khớp schema.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SchemaShadowingIT {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PostgreSQLContainer postgres;

	@Test
	void appliesV5() {
		List<String> versions = jdbc.queryForList(
				"select version from flyway_schema_history where success order by installed_rank", String.class);
		assertThat(versions).contains("5");
	}

	// ---------------------------------------------------------------- shadowing_lesson

	@Test
	void lessonAccentDefaultsToEnUs() {
		UUID lesson = insertLesson("OFFICE", "Họp đầu tuần");
		assertThat(jdbc.queryForObject("select accent from shadowing_lesson where id = ?", String.class, lesson))
			.isEqualTo("en-US");
	}

	@Test
	void lessonTopicMustBeKnown() {
		assertThatThrownBy(() -> insertLesson("TRAVEL", "Sân bay"))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void lessonTitleMustNotBeBlank() {
		assertThatThrownBy(() -> insertLesson("IELTS", "   ")).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void sortOrderIsUniquePerTopic() {
		// Số chưa dùng ở chủ đề nào, để phép thử cùng số ở chủ đề khác có nghĩa.
		int sortOrder = jdbc.queryForObject("select coalesce(max(sort_order), 0) + 1 from shadowing_lesson",
				Integer.class);
		insertLesson("IELTS", "Part 1", sortOrder);
		assertThatThrownBy(() -> insertLesson("IELTS", "Part 2", sortOrder))
			.isInstanceOf(DataIntegrityViolationException.class);
		insertLesson("DAILY", "Đi chợ", sortOrder);
	}

	// ---------------------------------------------------------------- shadowing_sentence

	@Test
	void sentenceAllowsMissingAudio() {
		UUID lesson = insertLesson("DAILY", "Chào hỏi");
		insertSentence(lesson, 1, "Good morning!", "Chào buổi sáng!", 1200, null);
		insertSentence(lesson, 2, "How are you?", "Bạn khỏe không?", 1100, "/audio/shadowing/daily-1/02.mp3");
		assertThat(jdbc.queryForObject("select count(*) from shadowing_sentence where lesson_id = ? and audio_url is null",
				Integer.class, lesson))
			.isEqualTo(1);
	}

	@Test
	void sentencePositionIsUniquePerLesson() {
		UUID lesson = insertLesson("OFFICE", "Gửi email");
		UUID other = insertLesson("OFFICE", "Gọi điện");
		insertSentence(lesson, 1, "Please find attached.", "Vui lòng xem tệp đính kèm.", 1500, null);
		assertThatThrownBy(() -> insertSentence(lesson, 1, "Thanks.", "Cảm ơn.", 800, null))
			.isInstanceOf(DataIntegrityViolationException.class);
		insertSentence(other, 1, "Hello, this is Lan.", "Xin chào, tôi là Lan.", 1300, null);
	}

	@Test
	void sentencePositionDurationAndTextAreChecked() {
		UUID lesson = insertLesson("IELTS", "Describe a place");
		assertThatThrownBy(() -> insertSentence(lesson, 0, "Zero.", "Không.", 900, null))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertSentence(lesson, 1, "No time.", "Không có thời lượng.", 0, null))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertSentence(lesson, 1, "  ", "Trống.", 900, null))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertSentence(lesson, 1, "Blank meaning.", " ", 900, null))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void deletingLessonDeletesItsSentencesAndAttempts() {
		UUID user = insertUser();
		UUID lesson = insertLesson("DAILY", "Sẽ xóa");
		insertSentence(lesson, 1, "Bye.", "Tạm biệt.", 700, null);
		insertAttempt(user, lesson, 50, 50, 50, 1);
		jdbc.update("delete from shadowing_lesson where id = ?", lesson);
		assertThat(jdbc.queryForObject("select count(*) from shadowing_sentence where lesson_id = ?", Integer.class,
				lesson))
			.isZero();
		assertThat(jdbc.queryForObject("select count(*) from shadowing_attempt where lesson_id = ?", Integer.class,
				lesson))
			.isZero();
	}

	// ---------------------------------------------------------------- shadowing_attempt

	@Test
	void scoresMustBeBetweenZeroAndHundred() {
		UUID user = insertUser();
		UUID lesson = insertLesson("OFFICE", "Thuyết trình");
		insertAttempt(user, lesson, 0, 100, 50, 1);
		assertThatThrownBy(() -> insertAttempt(user, lesson, 101, 50, 50, 1))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertAttempt(user, lesson, 50, -1, 50, 1))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertAttempt(user, lesson, 50, 50, 101, 1))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void attemptNeedsAtLeastOneSentence() {
		UUID user = insertUser();
		UUID lesson = insertLesson("DAILY", "Mua sắm");
		assertThatThrownBy(() -> insertAttempt(user, lesson, 50, 50, 50, 0))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void attemptIsIndexedByUserLessonAndNewestFirst() {
		String definition = jdbc.queryForObject(
				"select indexdef from pg_indexes where indexname = 'shadowing_attempt_user_lesson_created_idx'",
				String.class);
		assertThat(definition).contains("(user_id, lesson_id, created_at DESC)");
	}

	@Test
	void deletingUserDeletesTheirAttemptsButKeepsLessonsAndOtherUsers() {
		UUID alice = insertUser();
		UUID bob = insertUser();
		UUID lesson = insertLesson("IELTS", "Part 2: a hobby");
		insertSentence(lesson, 1, "I enjoy painting.", "Tôi thích vẽ.", 1000, null);
		insertAttempt(alice, lesson, 80, 70, 75, 1);
		insertAttempt(bob, lesson, 60, 60, 60, 1);

		jdbc.update("delete from app_user where id = ?", alice);

		assertThat(attemptCount(alice)).isZero();
		assertThat(attemptCount(bob)).isEqualTo(1);
		assertThat(jdbc.queryForObject("select count(*) from shadowing_sentence where lesson_id = ?", Integer.class,
				lesson))
			.isEqualTo(1);
	}

	// ---------------------------------------------------------------- nâng cấp từ v1.0

	/**
	 * Database riêng trong cùng container: chạy migration tới V4 (v1.0), ghi dữ liệu v1.0, rồi chạy tiếp các
	 * migration v1.1. Dữ liệu cũ phải còn nguyên.
	 */
	@Test
	void migratesDatabaseThatAlreadyHasV1Data() {
		String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
		jdbc.execute("create database " + database);
		try {
			DriverManagerDataSource dataSource = new DriverManagerDataSource(
					"jdbc:postgresql://%s:%d/%s".formatted(postgres.getHost(), postgres.getMappedPort(5432),
							database),
					postgres.getUsername(), postgres.getPassword());
			JdbcTemplate upgraded = new JdbcTemplate(dataSource);

			flyway(dataSource).target("4").load().migrate();
			UUID user = upgraded.queryForObject("""
					insert into app_user (username, display_name, password_hash)
					values ('v1.user', 'Người dùng v1', 'hash') returning id""", UUID.class);
			UUID category = upgraded.queryForObject(
					"insert into category (user_id, name) values (?, 'Du lịch') returning id", UUID.class, user);
			upgraded.update("""
					insert into word (user_id, category_id, term, meaning_text, box, next_review_at)
					values (?, ?, 'airport', 'sân bay', 2, now())""", user, category);

			MigrateResult result =flyway(dataSource).load().migrate();

			assertThat(result.success).isTrue();
			assertThat(upgraded.queryForList(
					"select version from flyway_schema_history where success order by installed_rank", String.class))
				.contains("4", "5");
			assertThat(upgraded.queryForObject("select count(*) from word where user_id = ?", Integer.class, user))
				.isEqualTo(1);
			assertThat(upgraded.queryForObject("select count(*) from grammar_topic where kind = 'TENSE'",
					Integer.class))
				.isEqualTo(12);
			UUID lesson = upgraded.queryForObject("""
					insert into shadowing_lesson (topic, title, sort_order)
					select 'OFFICE', 'Bài sau nâng cấp', coalesce(max(sort_order), 0) + 1
					from shadowing_lesson where topic = 'OFFICE'
					returning id""", UUID.class);
			upgraded.update("""
					insert into shadowing_attempt
					    (user_id, lesson_id, pronunciation_score, speed_score, total_score, sentences_practiced)
					values (?, ?, 90, 80, 85, 2)""", user, lesson);
			assertThat(upgraded.queryForObject("select count(*) from shadowing_attempt where user_id = ?",
					Integer.class, user))
				.isEqualTo(1);
		}
		finally {
			jdbc.execute("drop database if exists " + database + " with (force)");
		}
	}

	// ---------------------------------------------------------------- helpers

	private static FluentConfiguration flyway(DriverManagerDataSource dataSource) {
		return Flyway.configure().dataSource(dataSource).locations("classpath:db/migration");
	}

	private UUID insertUser() {
		String username = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
		return jdbc.queryForObject("""
				insert into app_user (username, display_name, password_hash)
				values (?, 'Người dùng', 'hash') returning id""", UUID.class, username);
	}

	/** Thứ tự kế tiếp trong chủ đề, để không trùng bài của test khác hay của seed. */
	private int nextSortOrder(String topic) {
		return jdbc.queryForObject("select coalesce(max(sort_order), 0) + 1 from shadowing_lesson where topic = ?",
				Integer.class, topic);
	}

	private UUID insertLesson(String topic, String title) {
		return insertLesson(topic, title, nextSortOrder(topic));
	}

	private UUID insertLesson(String topic, String title, int sortOrder) {
		return jdbc.queryForObject("""
				insert into shadowing_lesson (topic, title, sort_order) values (?, ?, ?) returning id""", UUID.class,
				topic, title, sortOrder);
	}

	private void insertSentence(UUID lessonId, int position, String textEn, String textVi, int durationMs,
			String audioUrl) {
		jdbc.update("""
				insert into shadowing_sentence (lesson_id, position, text_en, text_vi, duration_ms, audio_url)
				values (?, ?, ?, ?, ?, ?)""", lessonId, position, textEn, textVi, durationMs, audioUrl);
	}

	private void insertAttempt(UUID userId, UUID lessonId, int pronunciation, int speed, int total, int sentences) {
		jdbc.update("""
				insert into shadowing_attempt
				    (user_id, lesson_id, pronunciation_score, speed_score, total_score, sentences_practiced)
				values (?, ?, ?, ?, ?, ?)""", userId, lessonId, pronunciation, speed, total, sentences);
	}

	private int attemptCount(UUID userId) {
		return jdbc.queryForObject("select count(*) from shadowing_attempt where user_id = ?", Integer.class, userId);
	}

}
