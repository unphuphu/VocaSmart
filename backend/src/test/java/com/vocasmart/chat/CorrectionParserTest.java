package com.vocasmart.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

import com.vocasmart.chat.dto.CorrectionResponse;

class CorrectionParserTest {

	private final JsonMapper json = JsonMapper.builder().build();

	@Test
	void readsCorrectionObject() {
		CorrectionResponse result = CorrectionParser.parse(json,
				List.of("{\"corrected\":\" I went to school. \",\"explanation\":\"Dùng thì quá khứ.\"}"),
				"I go to school yesterday");

		assertThat(result).isEqualTo(new CorrectionResponse("I went to school.", "Dùng thì quá khứ."));
	}

	@Test
	void sameSentenceExceptCaseSpacesOrFinalPunctuationIsNotAMistake() {
		assertThat(CorrectionParser.parse(json, List.of("{\"corrected\":\"I like  coffee.\",\"explanation\":\"x\"}"),
				"i like coffee")).isNull();
		assertThat(CorrectionParser.parse(json, List.of("{\"corrected\":\"I’m fine!\"}"), "I'm fine")).isNull();
	}

	@Test
	void missingExplanationBecomesEmpty() {
		assertThat(CorrectionParser.parse(json, List.of("{\"corrected\":\"She goes home.\"}"), "She go home"))
			.isEqualTo(new CorrectionResponse("She goes home.", ""));
	}

	@Test
	void brokenOrInvalidBlocksGiveNullOrFallBackToNextBlock() {
		assertThat(CorrectionParser.parse(json, List.of(), "x")).isNull();
		assertThat(CorrectionParser.parse(json, List.of("{broken", "[1]", "{\"corrected\":1}", "{\"corrected\":\"  \"}"),
				"x")).isNull();
		assertThat(CorrectionParser.parse(json, List.of("{\"corrected\":\"" + "a".repeat(601) + "\"}"), "x")).isNull();
		assertThat(CorrectionParser.parse(json, List.of("oops", "{\"corrected\":\"He has two cats.\"}"),
				"He have two cats")).isEqualTo(new CorrectionResponse("He has two cats.", ""));
	}

	@Test
	void tooLongExplanationIsDroppedButCorrectionKept() {
		assertThat(CorrectionParser.parse(json,
				List.of("{\"corrected\":\"He has two cats.\",\"explanation\":\"" + "x".repeat(301) + "\"}"),
				"He have two cats")).isEqualTo(new CorrectionResponse("He has two cats.", ""));
	}

	@Test
	void memoTakesLastNonBlankBlockOnOneLineAndCapsLength() {
		assertThat(CorrectionParser.memo(List.of())).isNull();
		assertThat(CorrectionParser.memo(List.of(" ", ""))).isNull();
		assertThat(CorrectionParser.memo(List.of("old", "  Learner likes\n  trains. ", "  "))).isEqualTo("Learner likes trains.");
		assertThat(CorrectionParser.memo(List.of("m".repeat(1500)))).hasSize(1000);
	}

}
