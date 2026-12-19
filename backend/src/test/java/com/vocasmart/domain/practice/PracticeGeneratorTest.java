package com.vocasmart.domain.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.vocasmart.domain.practice.PracticeGenerator.Item;
import com.vocasmart.domain.practice.PracticeGenerator.Question;
import com.vocasmart.domain.practice.PracticeGenerator.Type;

/** Spec {@code SPEC-lesson-practice.md}, mục Sinh câu hỏi. */
class PracticeGeneratorTest {

	private static final List<Item> WORDS = List.of(
			new Item("1", "applicant", "NOUN", "ứng viên", "We received over 50 applicants for the position."),
			new Item("2", "hire", "VERB", "thuê, tuyển dụng", "We plan to hire two new developers."),
			new Item("3", "salary", "NOUN", "lương", "The salary is paid monthly."),
			new Item("4", "eligible", "ADJECTIVE", "đủ điều kiện", "Only full-time staff are eligible for the bonus."),
			new Item("5", "be responsible for", "PHRASE", "chịu trách nhiệm về", "She is responsible for payroll."),
			new Item("6", "bonus", "NOUN", "tiền thưởng", "Everyone got a bonus."),
			new Item("7", "package", "NOUN", "bưu kiện, gói hàng", "The package arrived."),
			new Item("8", "parcel", "NOUN", "bưu kiện, gói hàng", "The parcel is on the way."),
			new Item("9", "raise", "NOUN", "sự tăng lương", null));

	@Test
	void sameSeedGivesSameQuestions() {
		assertThat(PracticeGenerator.generate(WORDS, 42, 8)).isEqualTo(PracticeGenerator.generate(WORDS, 42, 8));
		assertThat(PracticeGenerator.generate(WORDS, 42, 8)).isNotEqualTo(PracticeGenerator.generate(WORDS, 43, 8));
	}

	@ParameterizedTest
	@ValueSource(longs = { 1, 2, 3, 99, 12345, 987654321 })
	void everyQuestionHasOneCorrectAnswerAmongFourDistinctOptions(long seed) {
		List<Question> questions = PracticeGenerator.generate(WORDS, seed, 30);

		assertThat(questions).hasSize(WORDS.size());
		assertThat(questions).extracting(Question::itemId).doesNotHaveDuplicates();
		for (Question q : questions) {
			Item item = WORDS.stream().filter(w -> w.id().equals(q.itemId())).findFirst().orElseThrow();
			assertThat(q.options()).as(q.toString()).hasSize(4).doesNotHaveDuplicates();
			assertThat(q.answer()).isBetween(0, 3);
			String correct = q.options().get(q.answer());
			switch (q.type()) {
				case MEANING, LISTEN -> {
					assertThat(q.prompt()).isEqualTo(item.term());
					assertThat(correct).isEqualTo(item.meaning());
				}
				case TERM -> {
					assertThat(q.prompt()).isEqualTo(item.meaning());
					assertThat(correct).isEqualTo(item.term());
				}
				case CLOZE -> {
					assertThat(q.prompt()).contains(PracticeGenerator.BLANK)
						.doesNotContain(item.term().toLowerCase(Locale.ROOT));
					assertThat(correct).isEqualTo(item.term());
				}
			}
		}
	}

	@Test
	void synonymsAreNeverBothOffered() {
		for (long seed = 0; seed < 200; seed++) {
			for (Question q : PracticeGenerator.generate(WORDS, seed, 30)) {
				if (q.itemId().equals("7") || q.itemId().equals("8")) {
					assertThat(q.options().stream().filter(o -> o.equals("package") || o.equals("parcel")))
						.as("seed %d %s", seed, q)
						.hasSizeLessThanOrEqualTo(1);
				}
			}
		}
	}

	@Test
	void typesRotateSoAllFourAppear() {
		List<Type> types = new ArrayList<>();
		for (long seed = 0; seed < 20; seed++) {
			PracticeGenerator.generate(WORDS, seed, 8).forEach(q -> types.add(q.type()));
		}
		assertThat(types).contains(Type.values());
	}

	@Test
	void countIsClampedToWordsAndLimit() {
		assertThat(PracticeGenerator.generate(WORDS, 7, 3)).hasSize(3);
		assertThat(PracticeGenerator.generate(WORDS, 7, 0)).hasSize(1);
		assertThat(PracticeGenerator.generate(WORDS, 7, 500)).hasSize(WORDS.size());
		assertThat(PracticeGenerator.generate(WORDS, 7, 5)).extracting(Question::index).containsExactly(0, 1, 2, 3, 4);
	}

	@Test
	void tooFewWordsGivesNoQuestions() {
		assertThat(PracticeGenerator.generate(WORDS.subList(0, 3), 1, 10)).isEmpty();
		List<Item> duplicates = List.of(WORDS.get(0), WORDS.get(1), WORDS.get(2),
				new Item("x", "Applicant ", "NOUN", "ứng viên", null));
		assertThat(PracticeGenerator.generate(duplicates, 1, 10)).isEmpty();
	}

	@Test
	void clozeBlanksTheTermOrItsPluralAndFallsBackWhenMissing() {
		assertThat(PracticeGenerator.cloze(WORDS.get(0))).hasValue("We received over 50 ___ for the position.");
		assertThat(PracticeGenerator.cloze(WORDS.get(1))).hasValue("We plan to ___ two new developers.");
		// "is responsible for" không chứa nguyên dạng "be responsible for".
		assertThat(PracticeGenerator.cloze(WORDS.get(4))).isEmpty();
		assertThat(PracticeGenerator.cloze(WORDS.get(8))).isEmpty();
		// Không khớp giữa từ: "hire" trong "hired" không phải -s/-es.
		assertThat(PracticeGenerator.cloze(new Item("h", "hire", "VERB", "thuê", "They hired me."))).isEmpty();
		assertThat(PracticeGenerator.cloze(new Item("c", "class", "NOUN", "lớp", "Two classes start today.")))
			.hasValue("Two ___ start today.");
	}

}
