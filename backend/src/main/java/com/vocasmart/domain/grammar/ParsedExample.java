package com.vocasmart.domain.grammar;

/**
 * Ví dụ ngữ pháp đã tách để hiển thị (kiến trúc mục 7.4). Chuỗi gốc vẫn lưu nguyên trong DB.
 *
 * @param exampleEn dòng đầu tiên (câu tiếng Anh), không bao giờ {@code null} (rỗng khi ví dụ rỗng)
 * @param exampleVi nghĩa tiếng Việt trong ngoặc đơn ở các dòng sau; {@code null} khi không tách được
 */
public record ParsedExample(String exampleEn, String exampleVi) {
}
