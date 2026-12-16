package com.vocasmart.vocabulary;

/**
 * Một từ đã qua {@code ImportValidator} (đã chuẩn hóa, đúng giới hạn), chờ ghi vào danh mục (PRD 4.11).
 *
 * @param partOfSpeech có thể {@code null}
 */
public record ImportedWord(String term, PartOfSpeech partOfSpeech, String meaning, String example,
		String exampleMeaning) {
}
