package com.vocasmart.lesson.dto;

import java.time.LocalDate;

import com.vocasmart.lesson.LessonStatus;

/**
 * Một buổi học ở danh sách (PRD 4.12). {@code masteredPercent} = số từ hộp ≥ 3 / tổng số từ, làm tròn xuống; buổi
 * không có từ ⇒ 0. {@code dueCount}: số từ của buổi đến hạn hôm nay. {@code practiceBestPercent}: điểm luyện tập cao
 * nhất, null ⇒ chưa làm xong bộ nào; {@code lastPracticedOn}: ngày luyện tập gần nhất theo múi giờ người dùng (Q63).
 */
public record LessonSummary(int session, String title, LocalDate studiedFrom, LocalDate studiedTo,
		LessonStatus status, long wordCount, long masteredCount, int masteredPercent, long dueCount, long grammarCount,
		long tenseCount, Integer practiceBestPercent, LocalDate lastPracticedOn) {
}
