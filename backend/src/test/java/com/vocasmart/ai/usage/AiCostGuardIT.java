package com.vocasmart.ai.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.it.MutableClock;
import com.vocasmart.it.TestcontainersConfiguration;

/** Trần chi phí hệ thống và ghi token theo (ngày UTC, nhà cung cấp, model) (kiến trúc mục 8.3). */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, AiCostGuardIT.ClockOverride.class })
class AiCostGuardIT {

	/** 03:00 ngày 06/12/2026 giờ Việt Nam = 20:00 ngày 05/12 UTC. */
	private static final Instant START = Instant.parse("2026-12-05T20:00:00Z");

	private static final LocalDate UTC_DAY = LocalDate.parse("2026-12-05");

	@Autowired
	AiCostGuard guard;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@BeforeEach
	void setUp() {
		clock.set(START);
		jdbc.update("delete from ai_cost_daily");
	}

	@Test
	void allowsCallsWhenNothingSpentYet() {
		assertThatCode(guard::checkAvailable).doesNotThrowAnyException();
	}

	@Test
	void recordAccumulatesTokensPerProviderAndModelEvenWhenFree() {
		guard.record("groq", "openai/gpt-oss-120b", new Usage(100, 40));
		guard.record("groq", "openai/gpt-oss-120b", new Usage(50, 10));
		guard.record("gemini", "gemini-2.5-flash", new Usage(7, 3));

		assertThat(jdbc.queryForObject(
				"select input_tokens from ai_cost_daily where day = ? and provider = 'groq' and model = 'openai/gpt-oss-120b'",
				Long.class, UTC_DAY)).isEqualTo(150);
		assertThat(jdbc.queryForObject(
				"select output_tokens from ai_cost_daily where day = ? and provider = 'groq' and model = 'openai/gpt-oss-120b'",
				Long.class, UTC_DAY)).isEqualTo(50);
		assertThat(jdbc.queryForObject("select count(*) from ai_cost_daily where day = ?", Integer.class, UTC_DAY))
			.isEqualTo(2);
		assertThat(jdbc.queryForObject("select sum(estimated_cost_usd) from ai_cost_daily", BigDecimal.class))
			.isEqualByComparingTo("0");
		assertThatCode(guard::checkAvailable).doesNotThrowAnyException();
	}

	@Test
	void blocksWithAiDisabledOnceTodaysCostReachesTheCap() {
		// Trần mặc định 0,66 USD; cộng hai nhà cung cấp khác nhau, dưới trần thì chưa chặn.
		insertCost("groq", "m1", "0.300000");
		insertCost("gemini", "m2", "0.359999");
		assertThatCode(guard::checkAvailable).doesNotThrowAnyException();

		insertCost("cloudflare", "m3", "0.000001");
		assertThatThrownBy(guard::checkAvailable).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.AI_DISABLED));
	}

	@Test
	void capUsesUtcDayNotUserDay() {
		// Chi phí của ngày UTC hôm qua không tính vào hôm nay.
		jdbc.update("insert into ai_cost_daily (day, provider, model, estimated_cost_usd) values (?, 'groq', 'm', 5)",
				UTC_DAY.minusDays(1));
		assertThatCode(guard::checkAvailable).doesNotThrowAnyException();

		insertCost("groq", "m", "1.000000");
		assertThatThrownBy(guard::checkAvailable).isInstanceOf(ApiException.class);
		// Qua 00:00 UTC sang ngày 06/12: chi phí ngày 05/12 không còn chặn.
		clock.set(Instant.parse("2026-12-06T00:00:01Z"));
		assertThatCode(guard::checkAvailable).doesNotThrowAnyException();
	}

	private void insertCost(String provider, String model, String cost) {
		jdbc.update("insert into ai_cost_daily (day, provider, model, estimated_cost_usd) values (?, ?, ?, ?::numeric)",
				UTC_DAY, provider, model, cost);
	}

	@TestConfiguration
	static class ClockOverride {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock(START);
		}

	}

}
