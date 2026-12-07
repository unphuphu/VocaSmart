package com.vocasmart.shadowing.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Điểm các câu đã luyện khi bấm *Hoàn thành bài* (PRD 4.8, Q34). Ràng buộc phụ thuộc bài (số câu tối đa, {@code position}
 * thuộc bài và không trùng) do service kiểm.
 */
public record ShadowingAttemptRequest(@NotEmpty @Valid List<@NotNull SentenceScoreRequest> sentences) {

	/** Điểm một câu do frontend chấm ({@code scoring.ts}), mỗi điểm 0–100. */
	public record SentenceScoreRequest(@NotNull @Min(1) Integer position,
			@NotNull @Min(0) @Max(100) Integer pronunciationScore, @NotNull @Min(0) @Max(100) Integer speedScore,
			@NotNull @Min(0) @Max(100) Integer totalScore) {
	}

}
