package com.vocasmart.vocabulary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Tạo / sửa danh mục (kiến trúc mục 11: tên 1–60, mô tả ≤ 200, tính sau khi cắt khoảng trắng). Mô tả rỗng ⇒ null.
 */
public record CategoryRequest(@NotBlank @Size(max = 60) String name, @Size(max = 200) String description) {

	public CategoryRequest {
		name = name == null ? null : name.strip();
		description = description == null || description.isBlank() ? null : description.strip();
	}

}
