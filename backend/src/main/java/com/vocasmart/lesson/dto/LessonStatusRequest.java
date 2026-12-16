package com.vocasmart.lesson.dto;

import jakarta.validation.constraints.NotNull;

import com.vocasmart.lesson.LessonStatus;

/** {@code PUT /lessons/{session}/status}. */
public record LessonStatusRequest(@NotNull LessonStatus status) {
}
