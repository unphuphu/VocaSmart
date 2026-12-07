package com.vocasmart.shadowing.dto;

import java.util.List;

/** Danh sách bài Shadowing theo thứ tự chủ đề (Công sở, IELTS, Hằng ngày) rồi thứ tự bài trong chủ đề. */
public record ShadowingLessonListResponse(List<ShadowingLessonSummary> items) {
}
