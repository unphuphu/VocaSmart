package com.vocasmart.vocabulary.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.vocasmart.vocabulary.PartOfSpeech;

/**
 * Thêm / sửa từ (kiến trúc mục 11: từ 1–80, nghĩa 1–200, ví dụ và nghĩa ví dụ ≤ 300, tính sau khi cắt khoảng trắng).
 * Trường không bắt buộc để trống ⇒ null.
 */
public record WordRequest(@NotNull UUID categoryId, @NotBlank @Size(max = 80) String term, PartOfSpeech partOfSpeech,
		@NotBlank @Size(max = 200) String meaning, @Size(max = 300) String example,
		@Size(max = 300) String exampleMeaning) {

	public WordRequest {
		term = term == null ? null : term.strip();
		meaning = meaning == null ? null : meaning.strip();
		example = blankToNull(example);
		exampleMeaning = blankToNull(exampleMeaning);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
