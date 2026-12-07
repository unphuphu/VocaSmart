package com.vocasmart.domain.shadowing;

/**
 * Điểm một lượt luyện bài Shadowing (Q34): mỗi loại điểm là trung bình của các câu đã luyện.
 *
 * @param sentencesPracticed số câu đã luyện, ≥ 1
 */
public record LessonScore(int pronunciation, int speed, int total, int sentencesPracticed) {
}
