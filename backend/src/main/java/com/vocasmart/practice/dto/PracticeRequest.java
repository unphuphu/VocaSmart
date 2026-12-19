package com.vocasmart.practice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** {@code POST /lessons/{session}/practice}. {@code count} thiếu ⇒ 12 câu. */
public record PracticeRequest(@Min(1) @Max(30) Integer count) {

	public static final int DEFAULT_COUNT = 12;

	public int countOrDefault() {
		return count == null ? DEFAULT_COUNT : count;
	}

}
