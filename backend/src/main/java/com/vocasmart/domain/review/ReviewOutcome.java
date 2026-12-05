package com.vocasmart.domain.review;

import java.time.LocalDate;

/**
 * Hộp và lịch ôn sau một câu trả lời (kiến trúc mục 7.2).
 *
 * @param newBox hộp Leitner mới, 0–5
 * @param nextReviewDate ngày ôn kế tiếp theo múi giờ người dùng; {@code null} khi lịch không đổi
 * @param scheduleChanged {@code false} ⇒ giữ nguyên hộp và {@code next_review_at}
 */
public record ReviewOutcome(int newBox, LocalDate nextReviewDate, boolean scheduleChanged) {

	public static ReviewOutcome unchanged(int box) {
		return new ReviewOutcome(box, null, false);
	}

}
