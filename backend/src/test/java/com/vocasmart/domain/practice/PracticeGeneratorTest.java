package com.vocasmart.domain.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.vocasmart.domain.practice.PracticeGenerator.Authored;
import com.vocasmart.domain.practice.PracticeGenerator.Item;
import com.vocasmart.domain.practice.PracticeGenerator.Question;
import com.vocasmart.domain.practice.PracticeGenerator.Sentence;
import com.vocasmart.domain.practice.PracticeGenerator.Skill;
import com.vocasmart.domain.practice.PracticeGenerator.Type;

/** Spec {@code SPEC-lesson-practice.md}, mục Sinh câu hỏi. */
class PracticeGeneratorTest {

	private static final List<Item> WORDS = List.of(
			new Item("1", "applicant", "NOUN", "ứng viên", "We received over 50 applicants for the position.",
					"Chúng tôi nhận hơn 50 hồ sơ ứng viên."),
			new Item("2", "hire", "VERB", "thuê, tuyển dụng", "We plan to hire two new developers.", null),
			new Item("3", "salary", "NOUN", "lương", "The salary is paid monthly.", null),
			new Item("4", "eligible", "ADJECTIVE", "đủ điều kiện", "Only full-time staff are eligible for the bonus.",
					null),
			new Item("5", "be responsible for", "PHRASE", "chịu trách nhiệm về", "She is responsible for payroll.",
					null),
			new Item("6", "bonus", "NOUN", "tiền thưởng", "Everyone got a bonus.", null),
			new Item("7", "package", "NOUN", "bưu kiện, gói hàng", "The package arrived.", null),
			new Item("8", "parcel", "NOUN", "bưu kiện, gói hàng", "The parcel is on the way.", null),
			new Item("9", "raise", "NOUN", "sự tăng lương", null, null));

	private static final List<Sentence> SENTENCES = List
		.of(new Sentence("The recruitment of new staff will begin next month.", "Việc tuyển dụng sẽ bắt đầu."));

	private static final List<Authored> AUTHORED = List.of(
			new Authored("e1", Skill.GRAMMAR, "All ___ must submit their documents.",
					null, List.of("applies", "applicable", "applications", "applicants"), 3, "Cần danh từ chỉ người."),
			new Authored("e2", Skill.LISTENING, null, "Have you sent your resume?",
					List.of("She's a new recruit.", "Yes, this morning.", "At the front entrance."), 1, null));

	private static List<Question> generate(long seed, int count) {
		return PracticeGenerator.generate(WORDS, SENTENCES, AUTHORED, seed, count);
	}

	@Test
	void sameSeedGivesSameQuestions() {
		assertThat(generate(42, 40)).isEqualTo(generate(42, 40));
		assertThat(generate(42, 40)).isNotEqualTo(generate(43, 40));
	}

	@ParameterizedTest
	@ValueSource(longs = { 1, 2, 3, 99, 12345, 987654321 })
	void everyQuestionIsAnswerable(long seed) {
		List<Question> questions = generate(seed, 40);

		assertThat(questions).hasSize(40);
		assertThat(questions).extracting(Question::index).containsExactlyElementsOf(range(40));
		for (Question q : questions) {
			if (q.type().choice()) {
				assertThat(q.options()).as(q.toString()).hasSizeBetween(2, 4).doesNotHaveDuplicates();
				assertThat(q.options().get(q.answer())).isEqualTo(q.answerText());
				assertThat(q.isCorrect(q.answer(), null)).isTrue();
				assertThat(q.isCorrect((q.answer() + 1) % q.options().size(), null)).isFalse();
				assertThat(q.isCorrect(null, q.answerText())).isFalse();
			}
			else {
				assertThat(q.options()).isEmpty();
				assertThat(q.answer()).isEqualTo(-1);
				assertThat(q.isCorrect(null, q.answerText())).as(q.toString()).isTrue();
				assertThat(q.isCorrect(0, "")).isFalse();
			}
			Item item = WORDS.stream().filter(w -> w.id().equals(q.itemId())).findFirst().orElse(null);
			switch (q.type()) {
				case MEANING, LISTEN -> {
					assertThat(q.prompt()).isEqualTo(item.term());
					assertThat(q.answerText()).isEqualTo(item.meaning());
				}
				case TERM -> {
					assertThat(q.prompt()).isEqualTo(item.meaning());
					assertThat(q.answerText()).isEqualTo(item.term());
				}
				case CLOZE -> {
					assertThat(q.prompt()).contains(PracticeGenerator.BLANK)
						.doesNotContain(item.term().toLowerCase(Locale.ROOT));
					assertThat(q.answerText()).isEqualTo(item.term());
				}
				case SPELL -> {
					assertThat(q.prompt()).isEqualTo(item.meaning());
					assertThat(q.hint()).startsWith(item.term().substring(0, 1)).hasSize(item.term().length());
				}
				case DICTATION -> assertThat(q.prompt()).isEqualTo(item.term());
				case ORDER -> {
					assertThat(q.itemId()).isNull();
					assertThat(q.tokens()).hasSizeBetween(4, 14);
					assertThat(String.join(" ", q.tokens())).isNotEqualTo(q.answerText());
					assertThat(q.tokens()).containsExactlyInAnyOrder(q.answerText().split(" "));
				}
				case PART5 -> {
					assertThat(q.itemId()).isEqualTo("e1");
					assertThat(q.answerText()).isEqualTo("applicants");
					assertThat(q.explanation()).isEqualTo("Cần danh từ chỉ người.");
				}
				case PART2 -> {
					assertThat(q.prompt()).isEqualTo("Have you sent your resume?");
					assertThat(q.answerText()).isEqualTo("Yes, this morning.");
				}
			}
		}
	}

	@Test
	void longSetMixesEveryTypeFromEasyToHard() {
		List<Question> questions = generate(5, 40);

		assertThat(questions).extracting(Question::type).contains(Type.values());
		// Nhận biết trước, vận dụng và bài soạn sẵn ở giữa, gõ và xếp câu cuối.
		List<Integer> tiers = questions.stream().map(q -> tier(q.type())).toList();
		assertThat(tiers).isSorted();
	}

	@Test
	void authoredExercisesComeOnceEach() {
		List<Question> questions = generate(9, 120);

		assertThat(questions).filteredOn(q -> q.type() == Type.PART5).hasSize(1);
		assertThat(questions).filteredOn(q -> q.type() == Type.PART2).hasSize(1);
	}

	@Test
	void synonymsAreNeverBothOfferedAndBothAcceptedWhenTyped() {
		for (long seed = 0; seed < 100; seed++) {
			for (Question q : generate(seed, 80)) {
				if (q.type().choice() && ("7".equals(q.itemId()) || "8".equals(q.itemId()))) {
					assertThat(q.options().stream().filter(o -> o.equals("package") || o.equals("parcel")))
						.as("seed %d %s", seed, q)
						.hasSizeLessThanOrEqualTo(1);
				}
				if (q.type() == Type.SPELL && "7".equals(q.itemId())) {
					assertThat(q.isCorrect(null, "Parcel")).isTrue();
				}
				if (q.type() == Type.DICTATION && "7".equals(q.itemId())) {
					assertThat(q.isCorrect(null, "parcel")).isFalse();
				}
			}
		}
	}

	@Test
	void countIsClampedToDataAndLimit() {
		assertThat(generate(7, 3)).hasSize(3);
		assertThat(generate(7, 0)).hasSize(1);
		assertThat(PracticeGenerator.generate(WORDS, SENTENCES, AUTHORED, 7, 500)).hasSizeLessThanOrEqualTo(
				PracticeGenerator.MAX_QUESTIONS);
		// 9 từ (8 khác nghĩa) × 6 dạng theo từ, câu xếp và 2 bài soạn sẵn đều có giới hạn.
		assertThat(generate(7, 120).size()).isLessThan(120);
	}

	@Test
	void tooFewWordsKeepsTypedAndOrderQuestionsOnly() {
		List<Question> questions = PracticeGenerator.generate(WORDS.subList(0, 3), List.of(), List.of(), 1, 20);

		assertThat(questions).isNotEmpty();
		assertThat(questions).extracting(Question::type)
			.allMatch(t -> t == Type.SPELL || t == Type.DICTATION || t == Type.ORDER);
		assertThat(PracticeGenerator.generate(List.of(), List.of(), List.of(), 1, 20)).isEmpty();
	}

	@Test
	void typedAnswersIgnoreCaseSpacesHyphensAndCurlyQuotes() {
		assertThat(PracticeGenerator.typedCorrect("  Follow-Up ", "follow up")).isTrue();
		assertThat(PracticeGenerator.typedCorrect("it\u2019s", "it's")).isTrue();
		assertThat(PracticeGenerator.typedCorrect("", "x")).isFalse();
		assertThat(PracticeGenerator.typedCorrect(null, "x")).isFalse();
		assertThat(PracticeGenerator.typedCorrect("salaries", "salary")).isFalse();
	}

	@Test
	void sentencesAreReadFromLessonDetails() {
		String details = """
				## Mục
				| công thức
				> The applicant gave an impressive presentation.
				= Ứng viên đã thuyết trình ấn tượng.
				> No meaning here.
				- gạch đầu dòng
				""";
		assertThat(PracticeGenerator.sentencesFromDetails(details)).containsExactly(
				new Sentence("The applicant gave an impressive presentation.", "Ứng viên đã thuyết trình ấn tượng."),
				new Sentence("No meaning here.", null));
		assertThat(PracticeGenerator.sentencesFromDetails(null)).isEmpty();
	}

	@Test
	void orderSkipsSentencesTooShortOrTooLong() {
		List<Sentence> sentences = List.of(new Sentence("Too short.", null),
				new Sentence("one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen",
						null),
				new Sentence("Please sign the contract today.", "Vui lòng ký hợp đồng hôm nay."));
		List<Question> questions = PracticeGenerator.generate(List.of(), sentences, List.of(), 3, 10);

		assertThat(questions).singleElement().satisfies(q -> {
			assertThat(q.type()).isEqualTo(Type.ORDER);
			assertThat(q.prompt()).isEqualTo("Vui lòng ký hợp đồng hôm nay.");
			assertThat(q.isCorrect(null, "please sign the contract today.")).isTrue();
			assertThat(q.isCorrect(null, "Please sign today the contract.")).isFalse();
		});
	}

	@Test
	void hintKeepsFirstLetterAndSeparators() {
		assertThat(PracticeGenerator.hint("follow-up")).isEqualTo("f_____-__");
		assertThat(PracticeGenerator.hint("be responsible for")).isEqualTo("b_ ___________ ___");
	}

	@Test
	void clozeBlanksTheTermOrItsPluralAndFallsBackWhenMissing() {
		assertThat(PracticeGenerator.cloze(WORDS.get(0))).hasValue("We received over 50 ___ for the position.");
		assertThat(PracticeGenerator.cloze(WORDS.get(1))).hasValue("We plan to ___ two new developers.");
		// "is responsible for" không chứa nguyên dạng "be responsible for".
		assertThat(PracticeGenerator.cloze(WORDS.get(4))).isEmpty();
		assertThat(PracticeGenerator.cloze(WORDS.get(8))).isEmpty();
		// Không khớp giữa từ: "hire" trong "hired" không phải -s/-es.
		assertThat(PracticeGenerator.cloze(new Item("h", "hire", "VERB", "thuê", "They hired me.", null))).isEmpty();
		assertThat(PracticeGenerator.cloze(new Item("c", "class", "NOUN", "lớp", "Two classes start today.", null)))
			.hasValue("Two ___ start today.");
	}

	private static int tier(Type type) {
		return switch (type) {
			case MEANING, LISTEN -> 0;
			case TERM, CLOZE, PART5, PART2 -> 1;
			case SPELL, DICTATION, ORDER -> 2;
		};
	}

	private static List<Integer> range(int n) {
		List<Integer> result = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			result.add(i);
		}
		return result;
	}

}
