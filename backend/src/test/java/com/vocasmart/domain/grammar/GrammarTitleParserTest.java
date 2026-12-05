package com.vocasmart.domain.grammar;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Kiến trúc mục 7.4, PRD 4.5 (ô Tiêu đề). */
class GrammarTitleParserTest {

	@Test
	void splitsVietnameseAndEnglishName() {
		assertThat(GrammarTitleParser.parse("Câu điều kiện loại 2 (Second Conditional)"))
			.isEqualTo(new ParsedTitle("Câu điều kiện loại 2", "Second Conditional"));
	}

	@Test
	void noParenthesesMeansNoEnglishName() {
		assertThat(GrammarTitleParser.parse("Câu bị động")).isEqualTo(new ParsedTitle("Câu bị động", null));
	}

	@Test
	void usesLastPairWhenThereAreSeveral() {
		assertThat(GrammarTitleParser.parse("Câu điều kiện (loại 2) (Second Conditional)"))
			.isEqualTo(new ParsedTitle("Câu điều kiện (loại 2)", "Second Conditional"));
	}

	@Test
	void nestedParenthesesStayInsideTheLastPair() {
		assertThat(GrammarTitleParser.parse("Mệnh đề quan hệ (Relative Clauses (defining))"))
			.isEqualTo(new ParsedTitle("Mệnh đề quan hệ", "Relative Clauses (defining)"));
	}

	@Test
	void nestedPairInsideVietnamesePartIsNotTheLastPair() {
		assertThat(GrammarTitleParser.parse("Đảo ngữ (với (not only)) (Inversion)"))
			.isEqualTo(new ParsedTitle("Đảo ngữ (với (not only))", "Inversion"));
	}

	@Test
	void textAfterLastPairStaysInVietnameseName() {
		assertThat(GrammarTitleParser.parse("Used to (Past Habits) quá khứ"))
			.isEqualTo(new ParsedTitle("Used to quá khứ", "Past Habits"));
	}

	@Test
	void emptyParenthesesAreDropped() {
		assertThat(GrammarTitleParser.parse("Câu bị động ()")).isEqualTo(new ParsedTitle("Câu bị động", null));
		assertThat(GrammarTitleParser.parse("Câu bị động (   )")).isEqualTo(new ParsedTitle("Câu bị động", null));
	}

	@Test
	void extraWhitespaceIsCollapsed() {
		assertThat(GrammarTitleParser.parse("  Câu   bị động   (  Passive    Voice  )  "))
			.isEqualTo(new ParsedTitle("Câu bị động", "Passive Voice"));
		assertThat(GrammarTitleParser.parse("Câu bị động\t(Passive\nVoice)"))
			.isEqualTo(new ParsedTitle("Câu bị động", "Passive Voice"));
	}

	@Test
	void emptyOrNullTitle() {
		assertThat(GrammarTitleParser.parse("")).isEqualTo(new ParsedTitle("", null));
		assertThat(GrammarTitleParser.parse("   ")).isEqualTo(new ParsedTitle("", null));
		assertThat(GrammarTitleParser.parse(null)).isEqualTo(new ParsedTitle("", null));
	}

	@Test
	void onlyParenthesesIsNotSplit() {
		assertThat(GrammarTitleParser.parse("(Passive Voice)")).isEqualTo(new ParsedTitle("(Passive Voice)", null));
	}

	@ParameterizedTest(name = "[{index}] \"{0}\" ⇒ titleVi \"{1}\", titleEn {2}")
	@CsvSource(delimiter = '|', nullValues = "NULL", textBlock = """
			Câu bị động (Passive        | Câu bị động (Passive    | NULL
			Câu bị động Passive)        | Câu bị động Passive)    | NULL
			Câu bị động ) (Passive      | Câu bị động ) (Passive  | NULL
			Câu (bị) động Voice)        | Câu động Voice)         | bị
			A (B) C (D                  | A C (D                  | B
			""")
	void unbalancedParenthesesUseLastMatchedPair(String input, String titleVi, String titleEn) {
		assertThat(GrammarTitleParser.parse(input)).isEqualTo(new ParsedTitle(titleVi, titleEn));
	}

}
