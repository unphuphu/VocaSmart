package com.vocasmart.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

import com.vocasmart.chat.dto.SuggestionResponse;

class SuggestionParserTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static List<SuggestionResponse> parse(String... blocks) {
		return SuggestionParser.parse(JSON, List.of(blocks));
	}

	@Test
	void parsesValidBlock() {
		assertThat(parse("[{\"en\":\"A latte, please.\",\"vi\":\"Cho tôi một ly latte.\"},{\"en\":\"No.\",\"vi\":\"Không.\"}]"))
			.containsExactly(new SuggestionResponse("A latte, please.", "Cho tôi một ly latte."),
					new SuggestionResponse("No.", "Không."));
	}

	@Test
	void cutsToThreeSuggestions() {
		String item = "{\"en\":\"a\",\"vi\":\"b\"}";

		assertThat(parse("[" + item + "," + item + "," + item + "," + item + "," + item + "]")).hasSize(3);
	}

	@Test
	void brokenJsonGivesNoSuggestionsAndNoError() {
		assertThat(parse("[{\"en\":\"a\",\"vi\":\"b\"")).isEmpty();
		assertThat(parse("[{\"en\":\"a\",\"vi\":\"b\"},{\"en\":\"c\",\"vi\":\"d\"]")).isEmpty();
		assertThat(parse("not json")).isEmpty();
		assertThat(parse("")).isEmpty();
		assertThat(parse("   ")).isEmpty();
	}

	@Test
	void nonArrayJsonGivesNoSuggestions() {
		assertThat(parse("{\"en\":\"a\",\"vi\":\"b\"}")).isEmpty();
		assertThat(parse("\"text\"")).isEmpty();
		assertThat(parse("null")).isEmpty();
		assertThat(parse("[]")).isEmpty();
	}

	@Test
	void invalidItemsAreSkipped() {
		assertThat(parse("[{\"en\":\"a\"},{\"vi\":\"b\"},{\"en\":1,\"vi\":\"b\"},{\"en\":\" \",\"vi\":\"b\"},null,"
				+ "\"x\",{\"en\":\"ok\",\"vi\":\"được\"}]"))
			.containsExactly(new SuggestionResponse("ok", "được"));
	}

	@Test
	void tooLongItemIsSkipped() {
		assertThat(parse("[{\"en\":\"" + "x".repeat(201) + "\",\"vi\":\"b\"}]")).isEmpty();
	}

	@Test
	void textIsStripped() {
		assertThat(parse("  [{\"en\":\"  hi  \",\"vi\":\" chào \"}]  "))
			.containsExactly(new SuggestionResponse("hi", "chào"));
	}

	@Test
	void firstBlockWithSuggestionsWins() {
		assertThat(parse("[broken", "[{\"en\":\"a\",\"vi\":\"b\"}]", "[{\"en\":\"c\",\"vi\":\"d\"}]"))
			.containsExactly(new SuggestionResponse("a", "b"));
	}

	@Test
	void noBlocksGivesNoSuggestions() {
		assertThat(SuggestionParser.parse(JSON, List.of())).isEmpty();
	}

}
