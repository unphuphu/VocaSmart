package com.vocasmart.domain.practice;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.vocasmart.domain.practice.ExerciseValidator.Raw;
import com.vocasmart.domain.practice.ExerciseValidator.Valid;
import com.vocasmart.domain.practice.PracticeGenerator.Skill;

/** Spec {@code SPEC-lesson-practice.md}, mục Bài tập soạn sẵn. */
class ExerciseValidatorTest {

	private static Raw raw(String type, String skill, String question, String audio, List<String> options,
			Integer answer) {
		return new Raw(type, skill, 5, question, audio, options, answer, "  Giải thích.  ");
	}

	@Test
	void validExercisesAreNormalised() {
		List<Valid> valid = ExerciseValidator.validate(List.of(
				raw("MCQ", "grammar", " All ___ must sign. ", null, List.of("apply", "applicants", " the\n form "), 1),
				raw(null, null, null, "Where is the meeting?", List.of("Room 5.", "At 3.", "Yes."), 0)));

		assertThat(valid).hasSize(2);
		assertThat(valid.get(0)).isEqualTo(new Valid(Skill.GRAMMAR, 5, "All ___ must sign.", null,
				List.of("apply", "applicants", "the form"), 1, "Giải thích."));
		assertThat(valid.get(1).skill()).isEqualTo(Skill.LISTENING);
		assertThat(valid.get(1).question()).isNull();
	}

	@Test
	void brokenExercisesAreSkippedOneByOne() {
		List<String> two = List.of("a", "b");
		List<Raw> raws = Arrays.asList(null, raw("ESSAY", null, "q", null, two, 0), raw(null, null, " ", null, two, 0),
				raw(null, null, "q", null, List.of("a"), 0), raw(null, null, "q", null, List.of("a", "b", "c", "d", "e"), 0),
				raw(null, null, "q", null, List.of("a", "A"), 0), raw(null, null, "q", null, Arrays.asList("a", null), 0),
				raw(null, null, "q", null, two, 2), raw(null, null, "q", null, two, null),
				raw(null, "VOCAB", "ok", null, two, 1));

		assertThat(ExerciseValidator.validate(raws)).singleElement()
			.satisfies(v -> assertThat(v.question()).isEqualTo("ok"));
		assertThat(ExerciseValidator.validate(null)).isEmpty();
	}

	@Test
	void unknownSkillIsGuessedAndPartOutOfRangeDropped() {
		Raw r = new Raw(null, "READING", 9, "q", null, List.of("a", "b"), 0, null);
		assertThat(ExerciseValidator.validate(List.of(r))).singleElement().satisfies(v -> {
			assertThat(v.skill()).isEqualTo(Skill.GRAMMAR);
			assertThat(v.toeicPart()).isNull();
			assertThat(v.explanation()).isNull();
		});
	}

	@Test
	void atMostThirtyExercisesAreKept() {
		List<Raw> raws = new ArrayList<>();
		for (int i = 0; i < 40; i++) {
			raws.add(raw(null, null, "q" + i, null, List.of("a", "b"), 0));
		}
		assertThat(ExerciseValidator.validate(raws)).hasSize(ExerciseValidator.MAX_EXERCISES);
	}

}
