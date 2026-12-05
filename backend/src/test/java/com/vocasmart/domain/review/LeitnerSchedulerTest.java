package com.vocasmart.domain.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Bảng kiến trúc mục 7.2 và trạng thái từ ở mục 4.5. */
class LeitnerSchedulerTest {

	private static final LocalDate TODAY = LocalDate.parse("2026-12-05");

	@ParameterizedTest(name = "[{index}] hộp {0}, {1}, đến hạn ⇒ hộp {2}, ôn lại sau {3} ngày")
	@CsvSource(textBlock = """
			0, TYPED_CORRECT,        1, 1
			2, TYPED_CORRECT,        3, 7
			4, FLASH_MASTERED,       5, 30
			5, TYPED_CORRECT,        5, 30
			5, FLASH_MASTERED,       5, 30
			0, FLASH_NEED_REVIEW,    1, 1
			1, FLASH_NEED_REVIEW,    1, 1
			3, FLASH_NEED_REVIEW,    3, 7
			3, TYPED_WRONG,          0, 0
			5, FLASH_NOT_REMEMBERED, 0, 0
			0, TYPED_WRONG,          0, 0
			""")
	void dueWordMovesAndIsRescheduled(int box, ReviewResult result, int newBox, int days) {
		ReviewOutcome outcome = LeitnerScheduler.apply(box, result, true, TODAY);

		assertThat(outcome).isEqualTo(new ReviewOutcome(newBox, TODAY.plusDays(days), true));
	}

	@ParameterizedTest(name = "[{index}] hộp {0}, {1}, chưa đến hạn ⇒ giữ nguyên")
	@CsvSource(textBlock = """
			2, TYPED_CORRECT
			3, FLASH_MASTERED
			5, TYPED_CORRECT
			1, FLASH_NEED_REVIEW
			4, FLASH_NEED_REVIEW
			""")
	void notDueCorrectOrNeedReviewKeepsBoxAndSchedule(int box, ReviewResult result) {
		assertThat(LeitnerScheduler.apply(box, result, false, TODAY)).isEqualTo(ReviewOutcome.unchanged(box));
	}

	@ParameterizedTest(name = "[{index}] hộp {0}, {1}, chưa đến hạn ⇒ về hộp 0, ôn ngay hôm nay")
	@CsvSource(textBlock = """
			4, TYPED_WRONG
			2, FLASH_NOT_REMEMBERED
			""")
	void notDueWrongStillResetsToBoxZero(int box, ReviewResult result) {
		assertThat(LeitnerScheduler.apply(box, result, false, TODAY)).isEqualTo(new ReviewOutcome(0, TODAY, true));
	}

	@Test
	void boxZeroIsAlwaysDueSoNeedReviewMovesToBoxOne() {
		assertThat(LeitnerScheduler.apply(0, ReviewResult.FLASH_NEED_REVIEW, false, TODAY))
			.isEqualTo(new ReviewOutcome(1, TODAY.plusDays(1), true));
		assertThat(LeitnerScheduler.apply(0, ReviewResult.TYPED_CORRECT, false, TODAY))
			.isEqualTo(new ReviewOutcome(1, TODAY.plusDays(1), true));
	}

	@ParameterizedTest(name = "hộp {0} ⇒ hôm nay + {1} ngày")
	@CsvSource(textBlock = """
			0, 0
			1, 1
			2, 3
			3, 7
			4, 14
			5, 30
			""")
	void nextReviewDateFollowsIntervals(int box, int days) {
		assertThat(LeitnerScheduler.nextReviewDate(box, TODAY)).isEqualTo(TODAY.plusDays(days));
	}

	@Test
	void rejectsBoxOutOfRange() {
		assertThatIllegalArgumentException().isThrownBy(() -> LeitnerScheduler.apply(6, ReviewResult.TYPED_CORRECT,
				true, TODAY));
		assertThatIllegalArgumentException().isThrownBy(() -> LeitnerScheduler.apply(-1, ReviewResult.TYPED_WRONG,
				true, TODAY));
	}

	@ParameterizedTest(name = "hộp {0} ⇒ {1}")
	@CsvSource(textBlock = """
			0, NOT_REMEMBERED
			1, NEEDS_REVIEW
			2, NEEDS_REVIEW
			3, MASTERED
			5, MASTERED
			""")
	void wordStatusFromBox(int box, WordStatus status) {
		assertThat(WordStatus.of(box)).isEqualTo(status);
		assertThat(WordStatus.isMastered(box)).isEqualTo(status == WordStatus.MASTERED);
	}

}
