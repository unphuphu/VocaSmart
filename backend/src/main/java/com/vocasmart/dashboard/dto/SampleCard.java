package com.vocasmart.dashboard.dto;

import java.util.UUID;

import com.vocasmart.vocabulary.PartOfSpeech;

/** Thẻ flashcard mẫu trên Tổng quan: từ đến hạn sớm nhất (kiến trúc mục 7.6). */
public record SampleCard(UUID wordId, String term, PartOfSpeech partOfSpeech, String meaning, String example,
		String exampleMeaning, UUID categoryId, String categoryName) {
}
