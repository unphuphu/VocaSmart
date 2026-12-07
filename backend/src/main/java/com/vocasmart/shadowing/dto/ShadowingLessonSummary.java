package com.vocasmart.shadowing.dto;

import java.util.UUID;

import com.vocasmart.shadowing.ShadowingTopic;

/**
 * Một bài trong danh sách Shadowing (PRD 4.8: chọn chủ đề, *Bài luyện khác*).
 *
 * @param accent giọng mẫu, hiện luôn {@code en-US} (Q50)
 * @param durationMs tổng độ dài các câu ở tốc độ 1.0x
 * @param lastAttempt lượt gần nhất của chính người gọi; {@code null} khi chưa luyện
 */
public record ShadowingLessonSummary(UUID id, ShadowingTopic topic, String title, String accent, int sentenceCount,
		long durationMs, ShadowingAttemptResponse lastAttempt) {
}
