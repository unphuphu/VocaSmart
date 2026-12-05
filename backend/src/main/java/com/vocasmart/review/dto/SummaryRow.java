package com.vocasmart.review.dto;

import java.util.UUID;

import com.vocasmart.domain.review.WordStatus;

/**
 * Một dòng của bảng Tổng hợp. Item chưa trả lời có {@code answered = false} và không kèm nghĩa, câu trả lời hay trạng
 * thái.
 */
public record SummaryRow(UUID itemId, int position, String term, String meaning, boolean answered, String answerText,
		String flashcardRating, Boolean correct, WordStatus wordStatus) {
}
