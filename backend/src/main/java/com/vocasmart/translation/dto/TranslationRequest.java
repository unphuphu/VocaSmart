package com.vocasmart.translation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body {@code POST /translations} (PRD 4.7, kiến trúc 8.5). {@code text} tối đa {@value #MAX_LENGTH} ký tự (đếm theo
 * {@code String.length()}, khớp bộ đếm "x / 500" của frontend) và không rỗng sau khi bỏ khoảng trắng đầu cuối.
 */
public record TranslationRequest(@NotBlank @Size(max = MAX_LENGTH) String text, @NotNull TranslationDirection direction) {

	public static final int MAX_LENGTH = 500;

}
