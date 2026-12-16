package com.vocasmart.importing.dto;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body của {@code POST /imports/preview} và {@code POST /imports} (PRD 4.11). {@code content} là nội dung người dùng
 * dán, nguyên văn (có thể còn khung ```json); tối đa 512 KB.
 */
public record ImportRequest(@NotBlank @Size(max = MAX_CONTENT) String content, @Valid Options options) {

	public static final int MAX_CONTENT = 512 * 1024;

	/**
	 * @param stripMeaningParentheses bỏ phần trong ngoặc ở nghĩa; null ⇒ bật
	 * @param updateExistingWords từ đã có trong danh mục: cập nhật nghĩa và ví dụ thay vì bỏ qua; null ⇒ bỏ qua
	 * @param topicCategories tên chủ đề (như trong file) ⇒ danh mục có sẵn để nhập vào thay cho danh mục cùng tên
	 */
	public record Options(Boolean stripMeaningParentheses, Boolean updateExistingWords,
			Map<String, UUID> topicCategories) {
	}

	public Options optionsOrDefault() {
		return options == null ? new Options(null, null, null) : options;
	}

}
