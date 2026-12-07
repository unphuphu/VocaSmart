package com.vocasmart.ai;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/**
 * Số lượt chat và dịch của người dùng trong một ngày (kiến trúc mục 4.4, 8.3). {@code day} theo múi giờ người dùng.
 * Ghi bằng câu {@code UPDATE ... WHERE count < hạn mức} nguyên tử ở service (Task 46), không qua entity.
 */
@Entity
@Table(name = "ai_usage_daily")
@IdClass(AiUsageDaily.Key.class)
public class AiUsageDaily {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@Id
	private LocalDate day;

	@Column(name = "chat_count", nullable = false)
	private int chatCount;

	@Column(name = "translate_count", nullable = false)
	private int translateCount;

	protected AiUsageDaily() {
	}

	public UUID getUserId() {
		return userId;
	}

	public LocalDate getDay() {
		return day;
	}

	public int getChatCount() {
		return chatCount;
	}

	public int getTranslateCount() {
		return translateCount;
	}

	/** Khóa chính {@code (user_id, day)}. */
	public static class Key implements Serializable {

		private UUID userId;

		private LocalDate day;

		protected Key() {
		}

		public Key(UUID userId, LocalDate day) {
			this.userId = userId;
			this.day = day;
		}

		public UUID getUserId() {
			return userId;
		}

		public LocalDate getDay() {
			return day;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && Objects.equals(userId, key.userId) && Objects.equals(day, key.day);
		}

		@Override
		public int hashCode() {
			return Objects.hash(userId, day);
		}

	}

}
