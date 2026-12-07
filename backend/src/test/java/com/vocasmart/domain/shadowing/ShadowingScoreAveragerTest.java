package com.vocasmart.domain.shadowing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** PRD 4.8, Q34: điểm bài = trung bình các câu đã luyện, làm tròn nửa lên. */
class ShadowingScoreAveragerTest {

	@Test
	void singleSentenceKeepsItsScores() {
		assertThat(ShadowingScoreAverager.average(List.of(new SentenceScore(88, 75, 83))))
			.isEqualTo(new LessonScore(88, 75, 83, 1));
	}

	@Test
	void averagesEachScoreTypeSeparately() {
		LessonScore score = ShadowingScoreAverager.average(
				List.of(new SentenceScore(90, 60, 80), new SentenceScore(70, 80, 70), new SentenceScore(80, 100, 90)));
		assertThat(score).isEqualTo(new LessonScore(80, 80, 80, 3));
	}

	@Test
	void totalIsAveragedFromSentenceTotalsNotRecomputed() {
		// Tổng của câu do frontend tính theo trọng số; backend không tính lại từ Phát âm/Tốc độ.
		LessonScore score = ShadowingScoreAverager
			.average(List.of(new SentenceScore(100, 0, 70), new SentenceScore(100, 0, 71)));
		assertThat(score).isEqualTo(new LessonScore(100, 0, 71, 2));
	}

	@ParameterizedTest(name = "[{index}] {0} ⇒ {1}")
	@CsvSource(delimiter = ';', textBlock = """
			82 83         ; 83
			82 82 83      ; 82
			82 83 83      ; 83
			0 1           ; 1
			0 0 1         ; 0
			99 100        ; 100
			100 100 100   ; 100
			0 0 0 0       ; 0
			10 20 30 41   ; 25
			10 20 30 42   ; 26
			10 20 30 40   ; 25
			""")
	void roundsHalfUp(String scores, int expected) {
		List<SentenceScore> sentences = Arrays.stream(scores.trim().split("\\s+"))
			.map(Integer::parseInt)
			.map(s -> new SentenceScore(s, s, s))
			.toList();
		LessonScore score = ShadowingScoreAverager.average(sentences);
		assertThat(score.pronunciation()).isEqualTo(expected);
		assertThat(score.speed()).isEqualTo(expected);
		assertThat(score.total()).isEqualTo(expected);
		assertThat(score.sentencesPracticed()).isEqualTo(sentences.size());
	}

	@Test
	void noSentenceIsRejected() {
		assertThatIllegalArgumentException().isThrownBy(() -> ShadowingScoreAverager.average(List.of()));
	}

	@ParameterizedTest
	@CsvSource({ "-1, 50, 50", "50, 101, 50", "50, 50, 101" })
	void scoreOutsideZeroToHundredIsRejected(int pronunciation, int speed, int total) {
		assertThatIllegalArgumentException().isThrownBy(() -> new SentenceScore(pronunciation, speed, total));
	}

}
