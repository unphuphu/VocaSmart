package com.vocasmart.review.dto;

/**
 * Kết quả phiên tới hiện tại (kiến trúc mục 5.4). {@code percentCorrect} = đúng / đã trả lời, làm tròn xuống; ba số
 * trạng thái đếm theo hộp của từ sau khi chấm ({@code box_after}).
 */
public record SessionStats(int answered, int correct, int percentCorrect, int mastered, int needsReview,
		int notRemembered) {
}
