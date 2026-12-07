package com.vocasmart.ai.usage;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.vocasmart.ai.config.AiProperties.Price;
import com.vocasmart.ai.gateway.Usage;

/**
 * Hàm thuần tính chi phí ước tính (USD) của một lần gọi: {@code (input × đơn giá vào + output × đơn giá ra) / 1 triệu}.
 * Làm tròn lên ở 6 chữ số thập phân (khớp {@code numeric(12,6)}) để ước tính không bao giờ thấp hơn thực tế; gói
 * free (đơn giá 0) luôn ra 0.
 */
final class CostCalculator {

	private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

	private static final int SCALE = 6;

	private CostCalculator() {
	}

	static BigDecimal cost(Usage usage, Price price) {
		if (price == null) {
			return BigDecimal.ZERO.setScale(SCALE);
		}
		BigDecimal input = BigDecimal.valueOf(price.input()).multiply(BigDecimal.valueOf(usage.inputTokens()));
		BigDecimal output = BigDecimal.valueOf(price.output()).multiply(BigDecimal.valueOf(usage.outputTokens()));
		return input.add(output).divide(MILLION, SCALE, RoundingMode.UP);
	}

	/** Đã chạm ngưỡng cảnh báo trong lần ghi này: trước đó dưới ngưỡng, sau đó từ ngưỡng trở lên. */
	static boolean crossedThreshold(BigDecimal before, BigDecimal after, BigDecimal threshold) {
		return before.compareTo(threshold) < 0 && after.compareTo(threshold) >= 0;
	}

}
