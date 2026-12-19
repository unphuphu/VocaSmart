package com.vocasmart.practice.dto;

import com.vocasmart.domain.practice.PracticeGenerator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /lessons/{session}/practice/check}: chấm một câu của bộ câu {@code seed}/{@code count}. Dạng trắc nghiệm
 * gửi {@code choice}; dạng gõ (SPELL, DICTATION) gửi chữ đã gõ, dạng xếp câu (ORDER) gửi câu đã xếp trong
 * {@code answer}. Thiếu câu trả lời ⇒ chấm sai (người học bỏ qua câu).
 */
public record PracticeCheckRequest(@NotNull Integer seed,
		@NotNull @Min(1) @Max(PracticeGenerator.MAX_QUESTIONS) Integer count,
		@NotNull @Min(0) @Max(PracticeGenerator.MAX_QUESTIONS - 1) Integer index, @Min(0) @Max(3) Integer choice,
		@Size(max = 500) String answer) {
}
