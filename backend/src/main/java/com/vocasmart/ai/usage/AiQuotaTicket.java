package com.vocasmart.ai.usage;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Một lượt đã được giữ chỗ. Mang theo {@code day} lúc tăng để hoàn lượt đúng ngày kể cả khi gọi AI kéo qua nửa đêm
 * giờ người dùng.
 *
 * @param used số lượt đã dùng trong ngày sau khi tính lượt này
 * @param limit hạn mức của loại lượt này
 */
public record AiQuotaTicket(UUID userId, LocalDate day, AiQuotaKind kind, int used, int limit) {

	/** Số lượt còn lại trong ngày (cho {@code remainingToday} của API Dịch). */
	public int remaining() {
		return Math.max(0, limit - used);
	}

}
