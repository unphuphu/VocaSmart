package com.vocasmart.domain.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SuggestionStreamFilterTest {

	private static final String BLOCK = "<suggestions>[{\"en\":\"Hi\",\"vi\":\"Chào\"}]</suggestions>";

	/** Chạy bộ lọc với các đoạn cho trước; trả các đoạn chữ đã phát ra theo từng lần {@code accept}. */
	private static Run run(List<String> chunks) {
		SuggestionStreamFilter filter = new SuggestionStreamFilter();
		List<String> emitted = new ArrayList<>();
		for (String chunk : chunks) {
			emitted.add(filter.accept(chunk));
		}
		return new Run(emitted, filter.finish());
	}

	private static List<String> chars(String text) {
		return text.chars().mapToObj(c -> String.valueOf((char) c)).toList();
	}

	private static Run runWhole(String text) {
		return run(List.of(text));
	}

	private record Run(List<String> emitted, SuggestionStreamFilter.Result result) {

		String shown() {
			return String.join("", emitted);
		}

	}

	@Test
	void textWithoutBlockPassesThroughUnchanged() {
		Run run = runWhole("That sounds great! What do you do?");

		assertThat(run.shown()).isEqualTo("That sounds great! What do you do?");
		assertThat(run.result().text()).isEqualTo("That sounds great! What do you do?");
		assertThat(run.result().blocks()).isEmpty();
	}

	@Test
	void blockIsHiddenWhenWholeTextArrivesAtOnce() {
		Run run = runWhole("Nice to meet you!\n" + BLOCK);

		assertThat(run.shown()).isEqualTo("Nice to meet you!\n");
		assertThat(run.result().text()).isEqualTo("Nice to meet you!");
		assertThat(run.result().blocks()).containsExactly("[{\"en\":\"Hi\",\"vi\":\"Chào\"}]");
	}

	@Test
	void tagSplitAtEveryCharacterNeverLeaksAnyPartOfTheTag() {
		String text = "Nice to meet you!\n" + BLOCK;
		Run run = run(chars(text));

		assertThat(run.shown()).isEqualTo("Nice to meet you!\n");
		assertThat(run.emitted()).noneMatch(piece -> piece.contains("<") || piece.contains("sugg"));
		assertThat(run.result().blocks()).containsExactly("[{\"en\":\"Hi\",\"vi\":\"Chào\"}]");
	}

	@Test
	void everySplitPointOfTheWholeTextGivesTheSameResult() {
		String text = "Hello there. How are you?\n" + BLOCK;
		for (int cut = 0; cut <= text.length(); cut++) {
			Run run = run(List.of(text.substring(0, cut), text.substring(cut)));
			assertThat(run.shown()).as("cắt tại %d", cut).isEqualTo("Hello there. How are you?\n");
			assertThat(run.result().blocks()).as("cắt tại %d", cut).hasSize(1);
		}
	}

	@Test
	void everyPieceEmittedSoFarIsAPrefixOfTheFinalText() {
		// Phần đã gửi cho người dùng không bao giờ chứa đầu thẻ rồi mới bị rút lại.
		String text = "Do you like <b>tea</b> or a < b? <sugg is not a tag.\n" + BLOCK;
		SuggestionStreamFilter filter = new SuggestionStreamFilter();
		StringBuilder shown = new StringBuilder();
		for (String c : chars(text)) {
			shown.append(filter.accept(c));
			assertThat(shown.toString()).doesNotContain("<suggestions").doesNotContain("</sugg");
		}
		assertThat(filter.finish().text()).isEqualTo("Do you like <b>tea</b> or a < b? <sugg is not a tag.");
	}

	@Test
	void lessThanSignThatIsNotATagIsEventuallyShown() {
		Run run = run(chars("1 < 2 and <3"));

		// "<3" ở cuối có thể là đầu thẻ nên chỉ hiện khi chắc chắn; "<" rồi "3" không phải đầu thẻ nên hiện ra.
		assertThat(run.shown()).isEqualTo("1 < 2 and <3");
	}

	@Test
	void incompleteOpeningTagAtEndOfStreamIsDropped() {
		Run run = run(chars("Bye! <sugg"));

		assertThat(run.shown()).isEqualTo("Bye! ");
		assertThat(run.result().text()).isEqualTo("Bye!");
		assertThat(run.result().blocks()).isEmpty();
	}

	@Test
	void unclosedBlockAtEndOfStreamIsDroppedAndNotShown() {
		Run run = run(chars("Bye! <suggestions>[{\"en\":\"a\""));

		assertThat(run.shown()).isEqualTo("Bye! ");
		assertThat(run.result().blocks()).isEmpty();
	}

	@Test
	void tagsAreMatchedIgnoringCase() {
		Run run = run(chars("Hi <Suggestions>[]</SUGGESTIONS>"));

		assertThat(run.shown()).isEqualTo("Hi ");
		assertThat(run.result().blocks()).containsExactly("[]");
	}

	@Test
	void strayClosingTagIsRemoved() {
		Run run = run(chars("Hello</suggestions> world"));

		assertThat(run.shown()).isEqualTo("Hello world");
		assertThat(run.result().blocks()).isEmpty();
	}

	@Test
	void severalBlocksAreAllHiddenAndKeptInOrder() {
		Run run = run(chars("A<suggestions>[1]</suggestions>B<suggestions>[2]</suggestions>C"));

		assertThat(run.shown()).isEqualTo("ABC");
		assertThat(run.result().blocks()).containsExactly("[1]", "[2]");
	}

	@Test
	void textAfterClosingTagIsStillShown() {
		Run run = run(chars("Hi " + BLOCK + " extra"));

		assertThat(run.shown()).isEqualTo("Hi  extra");
	}

	@Test
	void blockContainingAngleBracketsIsKeptWhole() {
		Run run = run(chars("Hi <suggestions>[{\"en\":\"a < b\",\"vi\":\"x\"}]</suggestions>"));

		assertThat(run.shown()).isEqualTo("Hi ");
		assertThat(run.result().blocks()).containsExactly("[{\"en\":\"a < b\",\"vi\":\"x\"}]");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "<", "<s", "<suggestions", "</", "</suggestions" })
	void emptyOrPartialInputNeverThrowsAndShowsNothing(String text) {
		Run run = run(chars(text));

		assertThat(run.shown()).isEmpty();
		assertThat(run.result().text()).isEmpty();
	}

	@Test
	void nullAndEmptyChunksAreIgnored() {
		SuggestionStreamFilter filter = new SuggestionStreamFilter();

		assertThat(filter.accept(null)).isEmpty();
		assertThat(filter.accept("")).isEmpty();
		assertThat(filter.accept("ok")).isEqualTo("ok");
	}

	@Test
	void vietnameseAndEmojiTextPassesThrough() {
		Run run = run(chars("Xin chào! 😀 Bạn khỏe không?\n" + BLOCK));

		assertThat(run.shown()).isEqualTo("Xin chào! 😀 Bạn khỏe không?\n");
	}

	private static final String ALL_BLOCKS = "Nice! Where do you go?\n"
			+ "<correction>{\"corrected\":\"I went to the park.\",\"explanation\":\"Dùng quá khứ.\"}</correction>\n"
			+ "<memo>Learner went to the park.</memo>\n" + BLOCK;

	@Test
	void correctionAndMemoBlocksAreHiddenAndCollectedSeparately() {
		Run run = runWhole(ALL_BLOCKS);

		assertThat(run.shown()).doesNotContain("<", ">", "corrected", "Learner");
		assertThat(run.result().text()).isEqualTo("Nice! Where do you go?");
		assertThat(run.result().corrections())
			.containsExactly("{\"corrected\":\"I went to the park.\",\"explanation\":\"Dùng quá khứ.\"}");
		assertThat(run.result().memos()).containsExactly("Learner went to the park.");
		assertThat(run.result().blocks()).containsExactly("[{\"en\":\"Hi\",\"vi\":\"Chào\"}]");
	}

	@Test
	void everySplitPointWithAllBlocksGivesTheSameResult() {
		for (int cut = 0; cut <= ALL_BLOCKS.length(); cut++) {
			Run run = run(List.of(ALL_BLOCKS.substring(0, cut), ALL_BLOCKS.substring(cut)));

			assertThat(run.result().text()).as("cắt tại %d", cut).isEqualTo("Nice! Where do you go?");
			assertThat(run.result().corrections()).as("cắt tại %d", cut).hasSize(1);
			assertThat(run.result().memos()).as("cắt tại %d", cut).containsExactly("Learner went to the park.");
			assertThat(run.result().blocks()).as("cắt tại %d", cut).hasSize(1);
		}
	}

	@Test
	void charByCharWithAllBlocksNeverLeaksATag() {
		Run run = run(chars(ALL_BLOCKS));

		assertThat(run.shown()).isEqualTo("Nice! Where do you go?\n\n\n");
		assertThat(run.result().memos()).containsExactly("Learner went to the park.");
	}

	@Test
	void blockEndsOnlyAtItsOwnClosingTag() {
		Run run = runWhole("Hi<memo>a </suggestions> b</memo>there");

		assertThat(run.result().text()).isEqualTo("Hithere");
		assertThat(run.result().memos()).containsExactly("a </suggestions> b");
		assertThat(run.result().blocks()).isEmpty();
	}

	@Test
	void unclosedMemoIsDropped() {
		Run run = runWhole("Hello<memo>half");

		assertThat(run.result().text()).isEqualTo("Hello");
		assertThat(run.result().memos()).isEmpty();
	}

}
