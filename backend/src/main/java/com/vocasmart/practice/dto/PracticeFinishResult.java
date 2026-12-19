package com.vocasmart.practice.dto;

import com.vocasmart.lesson.LessonStatus;

/**
 * Kết quả bộ luyện tập đã làm xong (Q63).
 *
 * @param correct số câu đúng (server chấm lại)
 * @param total số câu của bộ (có thể ít hơn {@code count} khi buổi ít từ)
 * @param percent {@code correct * 100 / total}, làm tròn xuống
 * @param passed đạt ngưỡng đánh dấu *Đã học*: bộ ít nhất 20 câu và đúng từ 80%
 * @param status trạng thái buổi sau khi ghi kết quả
 * @param statusChanged {@code true} nếu lần này buổi vừa thành *Đã học*
 */
public record PracticeFinishResult(int correct, int total, int percent, boolean passed, LessonStatus status,
		boolean statusChanged) {
}
