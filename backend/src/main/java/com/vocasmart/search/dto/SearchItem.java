package com.vocasmart.search.dto;

import java.util.UUID;

import com.vocasmart.search.SearchResultType;

/**
 * Một gợi ý trong ô tìm kiếm. {@code title} là phần chính hiển thị (từ tiếng Anh hoặc tên tiếng Anh của ngữ pháp),
 * {@code subtitle} là nghĩa tiếng Việt hoặc tên tiếng Việt. {@code categoryId} chỉ có với từ vựng, để mở đúng danh mục.
 */
public record SearchItem(SearchResultType type, UUID id, String title, String subtitle, UUID categoryId) {

}
