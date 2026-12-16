package com.vocasmart.lesson.dto;

import java.util.List;

/** {@code GET /lessons}: danh sách đã lọc, số buổi theo từng chip (không phụ thuộc bộ lọc) và lộ trình. */
public record LessonListResponse(List<LessonSummary> items, Counts counts, Roadmap roadmap) {

	public record Counts(long all, long notStarted, long inProgress, long done) {
	}

}
