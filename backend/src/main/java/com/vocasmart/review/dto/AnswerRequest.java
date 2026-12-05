package com.vocasmart.review.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.vocasmart.review.FlashcardRating;

/**
 * Trả lời từ hiện tại. Chế độ gõ nghĩa gửi {@code answerText} (rỗng hoặc thiếu là sai); Flashcard gửi
 * {@code flashcardRating}.
 */
public record AnswerRequest(@NotNull UUID itemId, @Size(max = 500) String answerText,
		FlashcardRating flashcardRating) {
}
