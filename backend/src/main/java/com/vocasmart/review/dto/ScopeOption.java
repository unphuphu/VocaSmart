package com.vocasmart.review.dto;

import java.util.UUID;

import com.vocasmart.review.ReviewScope;

/**
 * Một lựa chọn ở ô "Phạm vi". {@code count} là số từ phiên sẽ có (đã áp trần 50, hoặc 10 với chế độ ngẫu nhiên).
 * {@code categoryId} null ⇒ mọi danh mục.
 */
public record ScopeOption(ReviewScope scope, UUID categoryId, String categoryName, long count) {
}
