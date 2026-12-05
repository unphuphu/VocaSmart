package com.vocasmart.review.dto;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Từ đang hỏi. {@code meaning} và {@code exampleMeaning} chỉ có ở chế độ Flashcard; chế độ gõ nghĩa không trả nghĩa
 * trước khi trả lời (kiến trúc mục 5.4).
 */
public record CurrentItem(UUID itemId, int position, String term, String partOfSpeech, String categoryName,
		String example, @JsonInclude(JsonInclude.Include.NON_NULL) String meaning,
		@JsonInclude(JsonInclude.Include.NON_NULL) String exampleMeaning) {
}
