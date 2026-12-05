package com.vocasmart.grammar.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.vocasmart.grammar.GrammarStatus;

/**
 * Thêm / sửa cấu trúc ngữ pháp cá nhân (PRD 4.5, kiến trúc mục 11): tiêu đề 1–120, công thức 1–200, mô tả 1–500, ví
 * dụ 1–500 ký tự, tính sau khi cắt khoảng trắng hai đầu. Xuống dòng bên trong ví dụ được giữ nguyên.
 *
 * @param status trạng thái học, không bắt buộc: thêm mới bỏ trống ⇒ {@code NOT_STARTED}; sửa bỏ trống ⇒ giữ nguyên
 */
public record GrammarRequest(@NotBlank @Size(max = 120) String title, @NotBlank @Size(max = 200) String formula,
		@NotBlank @Size(max = 500) String description, @NotBlank @Size(max = 500) String example,
		GrammarStatus status) {

	public GrammarRequest {
		title = strip(title);
		formula = strip(formula);
		description = strip(description);
		example = strip(example);
	}

	private static String strip(String s) {
		return s == null ? null : s.strip();
	}

}
