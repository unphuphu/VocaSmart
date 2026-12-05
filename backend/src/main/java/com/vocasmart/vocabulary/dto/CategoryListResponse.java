package com.vocasmart.vocabulary.dto;

import java.util.List;

/**
 * Danh sách danh mục theo bộ lọc, kèm số **danh mục** khớp từng chip (Q19), tính trên toàn bộ danh mục chứ không
 * chỉ trang đang lọc.
 */
public record CategoryListResponse(List<CategorySummary> items, CategoryFilterCounts counts) {

	public record CategoryFilterCounts(long all, long dueToday, long mastered) {
	}

}
