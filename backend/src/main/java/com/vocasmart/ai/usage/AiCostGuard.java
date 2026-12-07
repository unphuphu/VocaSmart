package com.vocasmart.ai.usage;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.ai.AiCostDailyRepository;
import com.vocasmart.ai.config.AiProperties;
import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;

/**
 * Trần chi phí hệ thống (kiến trúc mục 8.3, Q31). Trước khi gọi AI: {@link #checkAvailable()} chặn bằng
 * {@code 503 AI_DISABLED} khi tổng chi phí ước tính hôm nay (UTC, mọi nhà cung cấp) đã chạm trần. Sau mỗi lần gọi:
 * {@link #record} cộng dồn token và chi phí vào {@code ai_cost_daily} theo {@code (day, provider, model)}. Mỗi
 * phương thức là một transaction ngắn riêng, không giữ kết nối DB trong lúc gọi AI. Trần không dương nghĩa là tắt AI.
 */
@Service
public class AiCostGuard {

	private static final Logger log = LoggerFactory.getLogger(AiCostGuard.class);

	private static final BigDecimal WARN_RATIO = new BigDecimal("0.8");

	private final AiCostDailyRepository repository;

	private final AiProperties properties;

	private final Clock clock;

	public AiCostGuard(AiCostDailyRepository repository, AiProperties properties, Clock clock) {
		this.repository = repository;
		this.properties = properties;
		this.clock = clock;
	}

	/** @throws ApiException {@code 503 AI_DISABLED} khi tổng chi phí hôm nay (UTC) đã đạt trần */
	@Transactional(readOnly = true)
	public void checkAvailable() {
		BigDecimal total = repository.sumEstimatedCostUsd(todayUtc());
		if (total.compareTo(cap()) >= 0) {
			throw new ApiException(ErrorCode.AI_DISABLED);
		}
	}

	/** Ghi token và chi phí của một lần gọi thành công; WARN một lần khi tổng hôm nay chạm 80% trần. */
	@Transactional
	public void record(String provider, String model, Usage usage) {
		BigDecimal cost = CostCalculator.cost(usage, properties.pricing().get(provider + "/" + model));
		LocalDate day = todayUtc();
		repository.addUsage(day, provider, model, usage.inputTokens(), usage.outputTokens(), cost);
		if (cost.signum() > 0) {
			BigDecimal after = repository.sumEstimatedCostUsd(day);
			BigDecimal threshold = cap().multiply(WARN_RATIO);
			if (CostCalculator.crossedThreshold(after.subtract(cost), after, threshold)) {
				log.warn("Chi phí AI hôm nay đạt 80% trần: {} / {} USD", after, cap());
			}
		}
	}

	private LocalDate todayUtc() {
		return LocalDate.now(clock.withZone(ZoneOffset.UTC));
	}

	private BigDecimal cap() {
		return BigDecimal.valueOf(properties.dailyCostCapUsd());
	}

}
