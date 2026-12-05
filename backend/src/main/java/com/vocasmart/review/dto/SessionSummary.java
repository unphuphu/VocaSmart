package com.vocasmart.review.dto;

import java.util.List;
import java.util.UUID;

import com.vocasmart.review.ReviewMode;
import com.vocasmart.review.ReviewScope;
import com.vocasmart.review.SessionStatus;

/** Bảng Tổng hợp kết quả. {@code wrongCount} là N của nút "Ôn lại N từ sai". */
public record SessionSummary(UUID id, ReviewMode mode, ReviewScope scope, UUID categoryId, String categoryName,
		SessionStatus status, int total, SessionStats stats, int wrongCount, List<SummaryRow> rows) {
}
