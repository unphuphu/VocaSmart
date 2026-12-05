package com.vocasmart.review.dto;

import java.util.UUID;

/** Một từ trong phiên, không kèm nghĩa. {@code correct} null khi chưa trả lời. */
public record ItemSummary(UUID itemId, int position, String term, boolean answered, Boolean correct) {
}
