package com.vocasmart.ai.usage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Hạn mức AI theo người dùng mỗi ngày (kiến trúc mục 8.3, PRD 4.6 và 4.7): {@code vocasmart.ai.quota.chat-per-day} và
 * {@code vocasmart.ai.quota.translate-per-day}, mặc định 100 mỗi loại. Giá trị không dương được đưa về mặc định.
 */
@ConfigurationProperties("vocasmart.ai.quota")
public record AiQuotaProperties(int chatPerDay, int translatePerDay) {

	public static final int DEFAULT_PER_DAY = 100;

	public AiQuotaProperties {
		chatPerDay = chatPerDay <= 0 ? DEFAULT_PER_DAY : chatPerDay;
		translatePerDay = translatePerDay <= 0 ? DEFAULT_PER_DAY : translatePerDay;
	}

	int limit(AiQuotaKind kind) {
		return kind == AiQuotaKind.CHAT ? chatPerDay : translatePerDay;
	}

}
