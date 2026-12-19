package com.vocasmart.practice.dto;

import java.util.List;

import com.vocasmart.domain.practice.PracticeGenerator;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /lessons/{session}/practice/finish} (Q63): nộp cả bộ câu {@code seed}/{@code count} khi làm xong. Server
 * chấm lại mọi câu như {@code /check}; câu không có trong {@code answers} hoặc không có câu trả lời là sai (bỏ qua).
 */
public record PracticeFinishRequest(@NotNull Integer seed,
		@NotNull @Min(1) @Max(PracticeGenerator.MAX_QUESTIONS) Integer count,
		@NotNull @Size(max = PracticeGenerator.MAX_QUESTIONS) List<@Valid @NotNull Answer> answers) {

	/** Câu trả lời của một câu, cùng quy ước với {@link PracticeCheckRequest}. */
	public record Answer(@NotNull @Min(0) @Max(PracticeGenerator.MAX_QUESTIONS - 1) Integer index,
			@Min(0) @Max(3) Integer choice, @Size(max = 500) String answer) {
	}

}
