package com.vocasmart.vocabulary.dto;

import java.util.UUID;

/** Một dòng của ô chọn danh mục (Thêm từ, Kiểm tra theo danh mục). */
public record CategoryOption(UUID id, String name, long wordCount, long dueCount) {

}
