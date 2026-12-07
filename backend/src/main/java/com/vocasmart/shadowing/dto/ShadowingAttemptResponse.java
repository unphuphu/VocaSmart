package com.vocasmart.shadowing.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Một lượt luyện bài Shadowing của chính người gọi (Q34): mỗi điểm 0–100 là trung bình các câu đã luyện.
 *
 * @param createdAt thời điểm nộp, UTC
 */
public record ShadowingAttemptResponse(UUID id, UUID lessonId, int pronunciationScore, int speedScore,
		int totalScore, int sentencesPracticed, Instant createdAt) {
}
