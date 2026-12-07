package com.vocasmart.ai.usage;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.vocasmart.ai.config.AiProperties.Price;
import com.vocasmart.ai.gateway.Usage;

class CostCalculatorTest {

	@Test
	void freeTierCostsZero() {
		assertThat(CostCalculator.cost(new Usage(1_000, 500), new Price(0, 0))).isEqualByComparingTo("0");
	}

	@Test
	void missingPriceCostsZero() {
		assertThat(CostCalculator.cost(new Usage(1_000, 500), null)).isEqualByComparingTo("0");
	}

	@Test
	void pricesPerMillionTokens() {
		// 2.000 token vào × 0,15 + 1.000 token ra × 0,60 = 0,0003 + 0,0006 = 0,0009 USD
		assertThat(CostCalculator.cost(new Usage(2_000, 1_000), new Price(0.15, 0.60))).isEqualByComparingTo("0.0009");
		assertThat(CostCalculator.cost(new Usage(1_000_000, 1_000_000), new Price(1, 2))).isEqualByComparingTo("3");
	}

	@Test
	void roundsUpSoEstimateNeverUndercounts() {
		// 1 token vào × 0,15 / 1.000.000 = 0,00000015 → làm tròn lên 0,000001
		assertThat(CostCalculator.cost(new Usage(1, 0), new Price(0.15, 0))).isEqualByComparingTo("0.000001");
	}

	@Test
	void zeroTokensCostZeroEvenWithPrice() {
		assertThat(CostCalculator.cost(new Usage(0, 0), new Price(5, 5))).isEqualByComparingTo("0");
	}

	@Test
	void warnsOnlyWhenCrossingThreshold() {
		BigDecimal threshold = new BigDecimal("0.528");
		assertThat(CostCalculator.crossedThreshold(new BigDecimal("0.5"), new BigDecimal("0.53"), threshold)).isTrue();
		assertThat(CostCalculator.crossedThreshold(new BigDecimal("0.528"), new BigDecimal("0.6"), threshold)).isFalse();
		assertThat(CostCalculator.crossedThreshold(new BigDecimal("0.1"), new BigDecimal("0.2"), threshold)).isFalse();
		assertThat(CostCalculator.crossedThreshold(new BigDecimal("0.5"), new BigDecimal("0.528"), threshold)).isTrue();
	}

}
