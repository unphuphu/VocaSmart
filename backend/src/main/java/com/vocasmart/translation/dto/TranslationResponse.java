package com.vocasmart.translation.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * @param remainingToday số lượt dịch còn lại hôm nay (theo ngày của người dùng), sau lượt này
 */
public record TranslationResponse(String translation, List<Highlight> highlights, int remainingToday) {

	/** {@code partOfSpeech} chỉ có khi thuộc 6 từ loại của từ vựng; không thì bỏ hẳn trường. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Highlight(String term, String meaning, String partOfSpeech) {
	}

}
