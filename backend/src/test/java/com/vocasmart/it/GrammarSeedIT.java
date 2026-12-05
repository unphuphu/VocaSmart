package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import com.vocasmart.domain.grammar.GrammarExampleParser;
import com.vocasmart.domain.grammar.ParsedExample;

/** Migration V2: 12 thì hệ thống (PRD 4.5, Q7). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class GrammarSeedIT {

	private static final String V2 = "db/migration/V2__seed_grammar_tenses.sql";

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
	void rerunningTheSeedIsSafe() throws Exception {
		jdbc.execute((java.sql.Connection connection) -> {
			ScriptUtils.executeSqlScript(connection, new ClassPathResource(V2));
			return null;
		});

		assertThat(jdbc.queryForObject("select count(*) from grammar_topic where kind = 'TENSE'", Integer.class))
			.isEqualTo(12);
	}

}
