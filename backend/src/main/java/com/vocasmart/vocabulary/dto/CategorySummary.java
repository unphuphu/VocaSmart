package com.vocasmart.vocabulary.dto;

import java.util.UUID;

/**
 * Một danh mục kèm số liệu suy ra (kiến trúc mục 4.5).
 *
 * @param dueCount số từ đến hạn hôm nay ({@code next_review_at < đầu ngày mai} theo múi giờ người dùng)
 * @param masteredPercent số từ hộp ≥ 3 / tổng số từ, làm tròn xuống; danh mục rỗng ⇒ 0
 * @param mastered có ≥ 1 từ và mọi từ hộp ≥ 3
 * @param completedToday có ≥ 1 từ được ôn hôm nay và không còn từ đến hạn
 */
public record CategorySummary(UUID id, String name, String description, long wordCount, long dueCount,
		long masteredCount, int masteredPercent, boolean mastered, boolean completedToday) {

}
