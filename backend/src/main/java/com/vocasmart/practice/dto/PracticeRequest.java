package com.vocasmart.practice.dto;

import com.vocasmart.domain.practice.PracticeGenerator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** {@code POST /lessons/{session}/practice}. {@code count} thiếu ⇒ {@value #DEFAULT_COUNT} câu. */
public record PracticeRequest(@Min(1) @Max(PracticeGenerator.MAX_QUESTIONS) Integer count) {

	public static final int DEFAULT_COUNT = 20;

	public int countOrDefault() {
		return count == null ? DEFAULT_COUNT : count;
	}

}
