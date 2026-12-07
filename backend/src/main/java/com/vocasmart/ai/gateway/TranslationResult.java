package com.vocasmart.ai.gateway;

import java.util.List;

/** Kết quả dịch (kiến trúc 8.5). {@code partOfSpeech} của {@link Highlight} có thể null. */
public record TranslationResult(String translation, List<Highlight> highlights) {

	public TranslationResult {
		highlights = List.copyOf(highlights);
	}

	public record Highlight(String term, String meaning, String partOfSpeech) {
	}

}
