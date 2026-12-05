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
 * Kiểm tra migration V1 (kiến trúc mục 2.1, 4.1, 4.3, 14): extension, hàm tìm kiếm không dấu và các ràng buộc
 * mà tầng ứng dụng dựa vào.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SchemaV1IT {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void appliesV1() {
		List<String> versions = jdbc.queryForList(
				"select version from flyway_schema_history where success order by installed_rank", String.class);
		assertThat(versions).contains("1");
	}

	@Test
	void extensionsLiveInExtensionsSchema() {
		List<String> rows = jdbc.queryForList("""
				select e.extname || '@' || n.nspname from pg_extension e
				join pg_namespace n on n.oid = e.extnamespace
				where e.extname in ('unaccent', 'pg_trgm') order by e.extname""", String.class);
		assertThat(rows).containsExactly("pg_trgm@extensions", "unaccent@extensions");
	}

	@Test
	void immutableUnaccentStripsVietnameseMarks() {
		String result = jdbc.queryForObject("select public.immutable_unaccent(lower('Kiên Cường Đà Nẵng'))",
				String.class);
		assertThat(result).isEqualTo("kien cuong da nang");
	}

	@Test
	void usernameIsUniqueCaseInsensitiveAndRestrictedToAllowedCharacters() {
		insertUser("an.nguyen");
		assertThatThrownBy(() -> insertUser("an.nguyen")).isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertUser("An.Nguyen")).isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertUser("ab")).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void appUserDefaultsMatchPrd() {
		UUID user = insertUser(uniqueUsername());
		assertThat(jdbc.queryForObject("select daily_goal from app_user where id = ?", Integer.class, user))
			.isEqualTo(25);
		assertThat(jdbc.queryForObject("select timezone from app_user where id = ?", String.class, user))
			.isEqualTo("Asia/Ho_Chi_Minh");
		assertThatThrownBy(() -> jdbc.update("update app_user set daily_goal = 201 where id = ?", user))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void categoryNameIsUniquePerUserCaseInsensitive() {
		UUID alice = insertUser(uniqueUsername());
		UUID bob = insertUser(uniqueUsername());
		insertCategory(alice, "IELTS Writing");
		assertThatThrownBy(() -> insertCategory(alice, "ielts writing"))
			.isInstanceOf(DataIntegrityViolationException.class);
		insertCategory(bob, "IELTS Writing");
	}

	@Test
	void blankCategoryNameIsRejected() {
		UUID user = insertUser(uniqueUsername());
		assertThatThrownBy(() -> insertCategory(user, "   ")).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void termIsUniquePerCategoryCaseInsensitiveButAllowedAcrossCategories() {
		UUID user = insertUser(uniqueUsername());
		UUID office = insertCategory(user, "Công sở");
		UUID ielts = insertCategory(user, "IELTS");
		insertWord(user, office, "Resilient", 0);
		assertThatThrownBy(() -> insertWord(user, office, "resilient", 0))
			.isInstanceOf(DataIntegrityViolationException.class);
		insertWord(user, ielts, "resilient", 0);
	}

	@Test
	void wordCannotPointAtAnotherUsersCategory() {
		UUID alice = insertUser(uniqueUsername());
		UUID bob = insertUser(uniqueUsername());
		UUID bobsCategory = insertCategory(bob, "Của Bob");
		assertThatThrownBy(() -> insertWord(alice, bobsCategory, "intrude", 0))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void boxMustBeBetweenZeroAndFive() {
		UUID user = insertUser(uniqueUsername());
		UUID category = insertCategory(user, "Hộp");
		insertWord(user, category, "five", 5);
		assertThatThrownBy(() -> insertWord(user, category, "six", 6))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void deletingCategoryDeletesItsWords() {
		UUID user = insertUser(uniqueUsername());
		UUID category = insertCategory(user, "Sẽ xóa");
		insertWord(user, category, "gone", 0);
		jdbc.update("delete from category where id = ?", category);
		assertThat(jdbc.queryForObject("select count(*) from word where category_id = ?", Integer.class, category))
			.isZero();
	}

	@Test
	void deletingUserDeletesAllTheirData() {
		UUID user = insertUser(uniqueUsername());
		UUID category = insertCategory(user, "Dữ liệu");
		insertWord(user, category, "data", 0);
		jdbc.update("insert into study_day (user_id, day, words_added) values (?, current_date, 1)", user);
		jdbc.update("delete from app_user where id = ?", user);
		assertThat(jdbc.queryForObject("select count(*) from word where user_id = ?", Integer.class, user)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from study_day where user_id = ?", Integer.class, user))
			.isZero();
	}

	@Test
	void onlyOneInProgressReviewSessionPerUser() {
		UUID user = insertUser(uniqueUsername());
		insertSession(user, "IN_PROGRESS");
		insertSession(user, "COMPLETED");
		assertThatThrownBy(() -> insertSession(user, "IN_PROGRESS"))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void tenseHasNoOwnerAndCustomStructureMustHaveOne() {
		UUID user = insertUser(uniqueUsername());
		assertThatThrownBy(() -> insertGrammar("TENSE", user)).isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertGrammar("CUSTOM", null)).isInstanceOf(DataIntegrityViolationException.class);
		insertGrammar("CUSTOM", user);
	}

	@Test
	void springSessionTablesExist() {
		assertThat(jdbc.queryForObject("select count(*) from spring_session", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from spring_session_attributes", Integer.class)).isZero();
	}

	private static String uniqueUsername() {
		return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
	}

	private UUID insertUser(String username) {
		return jdbc.queryForObject("""
				insert into app_user (username, display_name, password_hash)
				values (?, 'Người dùng', 'hash') returning id""", UUID.class, username);
	}

	private UUID insertCategory(UUID userId, String name) {
		return jdbc.queryForObject("insert into category (user_id, name) values (?, ?) returning id", UUID.class,
				userId, name);
	}

	private UUID insertWord(UUID userId, UUID categoryId, String term, int box) {
		return jdbc.queryForObject("""
				insert into word (user_id, category_id, term, meaning_text, box, next_review_at)
				values (?, ?, ?, 'nghĩa', ?, now()) returning id""", UUID.class, userId, categoryId, term, box);
	}

	private void insertSession(UUID userId, String status) {
		jdbc.update("""
				insert into review_session (user_id, mode, scope, status, started_at)
				values (?, 'RANDOM', 'ALL', ?, now())""", userId, status);
	}

	private void insertGrammar(String kind, UUID ownerId) {
		jdbc.update("""
				insert into grammar_topic (kind, owner_user_id, title_vi, formula, description, example)
				values (?, ?, 'Câu bị động', 'S + be + V3', 'Mô tả', 'It was built.')""", kind, ownerId);
	}

}
