package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import com.vocasmart.domain.grammar.GrammarExampleParser;
import com.vocasmart.domain.grammar.ParsedExample;

/** Migration V2: 12 thì hệ thống (PRD 4.5, Q7); V3: bài học chi tiết của 12 thì (Q46). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class GrammarSeedIT {

	private static final String V2 = "db/migration/V2__seed_grammar_tenses.sql";

	private static final String V3 = "db/migration/V3__grammar_tense_lessons.sql";

	/** Ký hiệu đầu dòng mà frontend hiểu (kiến trúc mục 7.4). Dòng không có ký hiệu là đoạn văn. */
	private static final Pattern MARKER = Pattern.compile("^(## |[|] |- |> |= ).*");

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void seedsTwelveSystemTensesWithFixedIds() {
		List<Map<String, Object>> rows = jdbc.queryForList("""
				select id, title_en, sort_order from grammar_topic
				where kind = 'TENSE' and owner_user_id is null order by sort_order""");

		assertThat(rows).hasSize(12);
		for (int i = 0; i < rows.size(); i++) {
			assertThat(rows.get(i).get("id"))
				.isEqualTo(UUID.fromString("00000000-0000-4000-a000-%012d".formatted(i + 1)));
			assertThat(rows.get(i).get("sort_order")).isEqualTo(i + 1);
		}
		assertThat(rows).extracting(r -> r.get("title_en"))
			.containsExactly("Present Simple", "Present Continuous", "Present Perfect", "Present Perfect Continuous",
					"Past Simple", "Past Continuous", "Past Perfect", "Past Perfect Continuous", "Future Simple",
					"Future Continuous", "Future Perfect", "Future Perfect Continuous");
	}

	@Test
	void everyExampleSplitsIntoEnglishAndVietnamese() {
		List<String> examples = jdbc.queryForList(
				"select example from grammar_topic where kind = 'TENSE' order by sort_order", String.class);

		assertThat(examples).hasSize(12).allSatisfy(example -> {
			ParsedExample parsed = GrammarExampleParser.parse(example);
			assertThat(parsed.exampleEn()).isNotBlank().doesNotContain("(");
			assertThat(parsed.exampleVi()).isNotBlank();
		});
	}

	@Test
	void everyTenseHasAWellFormedLesson() {
		List<String> lessons = jdbc.queryForList(
				"select details from grammar_topic where kind = 'TENSE' order by sort_order", String.class);

		assertThat(lessons).hasSize(12).allSatisfy(lesson -> {
			assertThat(lesson).isNotBlank();
			List<String> lines = lesson.strip().lines().map(String::strip).filter(l -> !l.isEmpty()).toList();
			assertThat(lines.get(0)).isEqualTo("## Định nghĩa");
			assertThat(lines).filteredOn(l -> l.startsWith("## ")).hasSizeGreaterThanOrEqualTo(5);
			assertThat(lines).filteredOn(l -> l.startsWith("> ")).hasSizeGreaterThanOrEqualTo(10);
			for (int i = 0; i < lines.size(); i++) {
				String line = lines.get(i);
				if (MARKER.matcher(line).matches()) {
					assertThat(line.substring(line.indexOf(' ') + 1)).as("dòng %s", line).isNotBlank();
				}
				// Mỗi câu ví dụ tiếng Anh có ngay một dòng nghĩa tiếng Việt và ngược lại.
				if (line.startsWith("> ")) {
					assertThat(lines.get(i + 1)).as("nghĩa của %s", line).startsWith("= ");
				}
				if (line.startsWith("= ")) {
					assertThat(lines.get(i - 1)).as("câu ví dụ trước %s", line).startsWith("> ");
				}
			}
		});
	}

	@Test
	void structuresHaveNoLesson() {
		assertThat(jdbc.queryForObject("select count(*) from grammar_topic where kind = 'CUSTOM' and details is not null",
				Integer.class))
			.isZero();
	}

	@Test
	void rerunningTheSeedIsSafe() throws Exception {
		String before = jdbc.queryForObject("select details from grammar_topic where sort_order = 1 and kind = 'TENSE'",
				String.class);
		jdbc.execute((java.sql.Connection connection) -> {
			ScriptUtils.executeSqlScript(connection, new ClassPathResource(V2));
			return null;
		});
		// V3 có dollar-quote chứa dấu chấm phẩy mà ScriptUtils không hiểu: gửi nguyên file như Flyway.
		jdbc.execute(new ClassPathResource(V3).getContentAsString(StandardCharsets.UTF_8));
		assertThat(jdbc.queryForObject("select details from grammar_topic where sort_order = 1 and kind = 'TENSE'",
				String.class))
			.isEqualTo(before);

		assertThat(jdbc.queryForObject("select count(*) from grammar_topic where kind = 'TENSE'", Integer.class))
			.isEqualTo(12);
	}

}
