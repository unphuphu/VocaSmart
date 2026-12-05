package com.vocasmart.grammar.dto;

import java.util.UUID;

import com.vocasmart.grammar.GrammarKind;
import com.vocasmart.grammar.GrammarStatus;

/**
 * Một thì/cấu trúc kèm trạng thái học của người gọi (PRD 4.5, kiến trúc mục 7.4).
 *
 * @param title tiêu đề đầy đủ: cấu trúc cá nhân là đúng chuỗi người dùng đã nhập (điền sẵn ở màn Sửa); thì hệ thống là
 * "titleVi (titleEn)"
 * @param titleEn {@code null} khi tiêu đề không có ngoặc
 * @param example ví dụ nguyên văn
 * @param exampleVi {@code null} khi không tách được nghĩa tiếng Việt
 * @param details bài học chi tiết dạng văn bản thuần theo ký hiệu đầu dòng (kiến trúc mục 7.4); chỉ thì hệ thống có
 * và chỉ có ở API chi tiết, còn lại {@code null}
 */
public record GrammarTopicResponse(UUID id, GrammarKind kind, String title, String titleVi, String titleEn,
		String formula, String description, String example, String exampleEn, String exampleVi, String details,
		GrammarStatus status) {
}
