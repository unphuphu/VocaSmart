package com.vocasmart.grammar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.vocasmart.grammar.GrammarStatus;

/**
 * Thêm / sửa cấu trúc ngữ pháp cá nhân (PRD 4.5, kiến trúc mục 11): tiêu đề 1–120, công thức 1–200 ký tự; mô tả và ví
 * dụ bắt buộc nhưng không giới hạn độ dài (Q47). Tính sau khi cắt khoảng trắng hai đầu. Xuống dòng bên trong được giữ.
 *
 * @param details bài học chi tiết, không bắt buộc, không giới hạn độ dài, cùng ký hiệu đầu dòng với 12 thì (kiến trúc
 * mục 7.4, Q48); trống hoặc chỉ có khoảng trắng ⇒ {@code null}
 * @param status trạng thái học, không bắt buộc: thêm mới bỏ trống ⇒ {@code NOT_STARTED}; sửa bỏ trống ⇒ giữ nguyên
 */
public record GrammarRequest(@NotBlank @Size(max = 120) String title, @NotBlank @Size(max = 200) String formula,
		@NotBlank String description, @NotBlank String example, String details, GrammarStatus status) {

	public GrammarRequest {
		title = strip(title);
		formula = strip(formula);
		description = strip(description);
		example = strip(example);
		details = details == null || details.isBlank() ? null : details.strip();
	}

	private static String strip(String s) {
		return s == null ? null : s.strip();
	}

}
