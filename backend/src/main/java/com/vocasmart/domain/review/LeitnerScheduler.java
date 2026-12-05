package com.vocasmart.domain.review;

import java.time.LocalDate;

/**
 * Lịch ôn Leitner 6 hộp (PRD 4.4, kiến trúc mục 7.2, Q14). Hàm thuần, chỉ dùng JDK; "hôm nay" truyền qua tham số.
 *
 * <table>
 * <tr><th>Kết quả</th><th>Đến hạn</th><th>Chưa đến hạn</th></tr>
 * <tr><td>TYPED_CORRECT, FLASH_MASTERED</td><td>min(box + 1, 5)</td><td>giữ nguyên</td></tr>
 * <tr><td>FLASH_NEED_REVIEW</td><td>max(box, 1)</td><td>giữ nguyên</td></tr>
 * <tr><td>TYPED_WRONG, FLASH_NOT_REMEMBERED</td><td>0</td><td>0</td></tr>
 * </table>
 */
public final class LeitnerScheduler {

	public static final int MIN_BOX = 0;

	public static final int MAX_BOX = 5;

	/** Số ngày tới lần ôn kế tiếp theo hộp mới. */
	private static final int[] INTERVAL_DAYS = { 0, 1, 3, 7, 14, 30 };

	private LeitnerScheduler() {
	}

	/**
	 * @param isDue từ đến hạn tại thời điểm trả lời; hộp 0 luôn coi là đến hạn
	 */
	public static ReviewOutcome apply(int box, ReviewResult result, boolean isDue, LocalDate today) {
		if (box < MIN_BOX || box > MAX_BOX) {
			throw new IllegalArgumentException("Hộp phải từ 0 đến 5: " + box);
		}
		boolean due = isDue || box == MIN_BOX;
		return switch (result) {
			case TYPED_CORRECT, FLASH_MASTERED -> due ? schedule(Math.min(box + 1, MAX_BOX), today)
					: ReviewOutcome.unchanged(box);
			case FLASH_NEED_REVIEW -> due ? schedule(Math.max(box, 1), today) : ReviewOutcome.unchanged(box);
			case TYPED_WRONG, FLASH_NOT_REMEMBERED -> schedule(MIN_BOX, today);
		};
	}

	public static LocalDate nextReviewDate(int box, LocalDate today) {
		return today.plusDays(INTERVAL_DAYS[box]);
	}

	private static ReviewOutcome schedule(int newBox, LocalDate today) {
		return new ReviewOutcome(newBox, nextReviewDate(newBox, today), true);
	}

}
