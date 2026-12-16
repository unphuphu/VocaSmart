package com.vocasmart.review.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.vocasmart.review.ReviewMode;
import com.vocasmart.review.ReviewScope;

/**
 * Tạo phiên ôn tập. {@code categoryId} bắt buộc với {@code CATEGORY}, tùy chọn với {@code DUE_TODAY}.
 * {@code lessonId} bắt buộc với {@code LESSON} (Phase 9).
 */
public record CreateSessionRequest(@NotNull ReviewMode mode, @NotNull ReviewScope scope, UUID categoryId,
		UUID lessonId) {
}
