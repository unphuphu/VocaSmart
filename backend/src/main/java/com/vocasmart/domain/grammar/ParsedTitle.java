package com.vocasmart.domain.grammar;

/**
 * Tiêu đề cấu trúc ngữ pháp đã tách (kiến trúc mục 7.4).
 *
 * @param titleVi tên tiếng Việt, không bao giờ {@code null} (rỗng khi tiêu đề rỗng)
 * @param titleEn tên tiếng Anh lấy từ cặp ngoặc cuối cùng; {@code null} khi không có
 */
public record ParsedTitle(String titleVi, String titleEn) {
}
