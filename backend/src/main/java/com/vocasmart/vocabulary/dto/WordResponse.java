package com.vocasmart.vocabulary.dto;

import java.time.Instant;
import java.util.UUID;

import com.vocasmart.vocabulary.PartOfSpeech;

/**
 * Một từ vựng (kiến trúc mục 4.5).
 *
 * @param mastered hộp ≥ 3 (huy hiệu "Đã thuộc"; ngược lại "Cần ôn")
 * @param dueToday {@code nextReviewAt} trước đầu ngày mai theo múi giờ người dùng
 */
public record WordResponse(UUID id, UUID categoryId, String categoryName, String term, PartOfSpeech partOfSpeech,
		String meaning, String example, String exampleMeaning, int box, boolean mastered, boolean dueToday,
		Instant nextReviewAt, Instant lastReviewedAt, Instant createdAt) {

}
