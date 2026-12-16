package com.vocasmart.review.dto;

import java.util.List;
import java.util.UUID;

import com.vocasmart.review.ReviewMode;
import com.vocasmart.review.ReviewScope;
import com.vocasmart.review.SessionStatus;

/**
 * Trạng thái một phiên ôn tập. Phạm vi rỗng ⇒ {@code id} và {@code status} null, {@code items} rỗng (không tạo phiên).
 * {@code lessonId}, {@code lessonSession}: buổi học của phạm vi {@code LESSON}, null với phạm vi khác.
 * {@code current} null khi đã trả lời hết. {@code position} là số thứ tự (từ 1) của từ hiện tại trong "k / N".
 */
public record ReviewSessionView(UUID id, ReviewMode mode, ReviewScope scope, UUID categoryId, String categoryName,
		SessionStatus status, int total, int answered, int position, CurrentItem current, List<String> upcoming,
		List<ItemSummary> items, SessionStats stats, UUID lessonId, Integer lessonSession) {
}
