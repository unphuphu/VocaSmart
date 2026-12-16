package com.vocasmart.lesson.dto;

import java.util.List;
import java.util.UUID;

import com.vocasmart.grammar.dto.GrammarTopicResponse;
import com.vocasmart.vocabulary.dto.WordResponse;

/**
 * {@code GET /lessons/{session}}: một buổi học đầy đủ (PRD 4.12). {@code lessonId} dùng cho phạm vi ôn {@code LESSON}. Từ nhóm theo danh mục theo thứ tự xuất hiện;
 * {@code grammar} có bài học chi tiết; {@code tenses} là thì hệ thống đã học trong buổi. {@code prevSession},
 * {@code nextSession}: buổi đã nhập gần nhất trước/sau, null nếu không có.
 */
public record LessonDetail(UUID lessonId, LessonSummary lesson, Integer prevSession, Integer nextSession, List<Topic> topics,
		List<GrammarTopicResponse> grammar, List<GrammarTopicResponse> tenses) {

	public record Topic(UUID categoryId, String categoryName, List<WordResponse> words) {
	}

}
