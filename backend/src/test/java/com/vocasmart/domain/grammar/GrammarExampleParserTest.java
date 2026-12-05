package com.vocasmart.domain.grammar;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Kiến trúc mục 7.4, PRD 4.5 (ô Ví dụ: câu tiếng Anh, xuống dòng, nghĩa tiếng Việt trong ngoặc đơn). */
class GrammarExampleParserTest {

	@Test
	void splitsEnglishLineAndVietnameseMeaning() {
		assertThat(GrammarExampleParser.parse("She reviews new words every morning.\n(Cô ấy ôn từ mới mỗi buổi sáng.)"))
			.isEqualTo(new ParsedExample("She reviews new words every morning.", "Cô ấy ôn từ mới mỗi buổi sáng."));
	}

	@Test
	void acceptsWindowsLineBreaks() {
		assertThat(GrammarExampleParser.parse("It was built.\r\n(Nó đã được xây.)"))
			.isEqualTo(new ParsedExample("It was built.", "Nó đã được xây."));
	}

	@Test
	void singleLineHasNoVietnamese() {
		assertThat(GrammarExampleParser.parse("It was built."))
			.isEqualTo(new ParsedExample("It was built.", null));
	}

	@Test
	void parenthesesOnTheSameLineAreNotSplit() {
		assertThat(GrammarExampleParser.parse("It was built. (Nó đã được xây.)"))
			.isEqualTo(new ParsedExample("It was built. (Nó đã được xây.)", null));
	}

	@Test
	void secondLineWithoutParenthesesHasNoVietnamese() {
		assertThat(GrammarExampleParser.parse("It was built.\nNó đã được xây."))
			.isEqualTo(new ParsedExample("It was built.", null));
		assertThat(GrammarExampleParser.parse("It was built.\n(Nó đã được xây."))
			.isEqualTo(new ParsedExample("It was built.", null));
		assertThat(GrammarExampleParser.parse("It was built.\nNó (đã) được xây."))
			.isEqualTo(new ParsedExample("It was built.", null));
	}

	@Test
	void severalPairsOnSecondLineAreNotOneMeaning() {
		assertThat(GrammarExampleParser.parse("It was built.\n(Nó) (đã được xây.)"))
			.isEqualTo(new ParsedExample("It was built.", null));
	}

	@Test
	void nestedParenthesesInsideMeaningAreKept() {
		assertThat(GrammarExampleParser.parse("I used to smoke.\n(Tôi từng hút thuốc (giờ đã bỏ).)"))
			.isEqualTo(new ParsedExample("I used to smoke.", "Tôi từng hút thuốc (giờ đã bỏ)."));
	}

	@Test
	void emptyParenthesesHaveNoVietnamese() {
		assertThat(GrammarExampleParser.parse("It was built.\n()")).isEqualTo(new ParsedExample("It was built.", null));
		assertThat(GrammarExampleParser.parse("It was built.\n(   )"))
			.isEqualTo(new ParsedExample("It was built.", null));
	}

	@Test
	void extraWhitespaceAndBlankLinesAreIgnored() {
		assertThat(GrammarExampleParser.parse("\n   It was built.   \n\n   (  Nó đã   được xây.  )  \n"))
			.isEqualTo(new ParsedExample("It was built.", "Nó đã được xây."));
	}

	@Test
	void meaningSpanningSeveralLinesIsJoined() {
		assertThat(GrammarExampleParser.parse("It was built.\n(Nó đã\nđược xây.)"))
			.isEqualTo(new ParsedExample("It was built.", "Nó đã được xây."));
	}

	@Test
	void emptyOrNullExample() {
		assertThat(GrammarExampleParser.parse("")).isEqualTo(new ParsedExample("", null));
		assertThat(GrammarExampleParser.parse("  \n ")).isEqualTo(new ParsedExample("", null));
		assertThat(GrammarExampleParser.parse(null)).isEqualTo(new ParsedExample("", null));
	}

}
