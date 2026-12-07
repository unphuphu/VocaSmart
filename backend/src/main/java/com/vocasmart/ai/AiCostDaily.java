package com.vocasmart.ai;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/**
 * Token và chi phí ước tính theo ngày UTC, nhà cung cấp và model (kiến trúc mục 4.4, 8.3). Toàn hệ thống, không có
 * {@code user_id}. Trần chi phí tính trên tổng mọi dòng trong ngày. Ghi bằng upsert ở service (Task 46).
 */
@Entity
@Table(name = "ai_cost_daily")
@IdClass(AiCostDaily.Key.class)
public class AiCostDaily {

	@Id
	private LocalDate day;

	@Id
	private String provider;

	@Id
	private String model;

	@Column(name = "input_tokens", nullable = false)
	private long inputTokens;

	@Column(name = "output_tokens", nullable = false)
	private long outputTokens;

	@Column(name = "estimated_cost_usd", nullable = false)
	private BigDecimal estimatedCostUsd;

	protected AiCostDaily() {
	}

	public LocalDate getDay() {
		return day;
	}

	public String getProvider() {
		return provider;
	}

	public String getModel() {
		return model;
	}

	public long getInputTokens() {
		return inputTokens;
	}

	public long getOutputTokens() {
		return outputTokens;
	}

	public BigDecimal getEstimatedCostUsd() {
		return estimatedCostUsd;
	}

	/** Khóa chính {@code (day, provider, model)}. */
	public static class Key implements Serializable {

		private LocalDate day;

		private String provider;

		private String model;

		protected Key() {
		}

		public Key(LocalDate day, String provider, String model) {
			this.day = day;
			this.provider = provider;
			this.model = model;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && Objects.equals(day, key.day) && Objects.equals(provider, key.provider)
					&& Objects.equals(model, key.model);
		}

		@Override
		public int hashCode() {
			return Objects.hash(day, provider, model);
		}

	}

}
