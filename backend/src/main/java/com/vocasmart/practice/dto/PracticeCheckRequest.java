package com.vocasmart.practice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** {@code POST /lessons/{session}/practice/check}: chấm một câu của bộ câu {@code seed}/{@code count}. */
public record PracticeCheckRequest(@NotNull Integer seed, @NotNull @Min(1) @Max(30) Integer count,
		@NotNull @Min(0) @Max(29) Integer index, @NotNull @Min(0) @Max(3) Integer choice) {
}
