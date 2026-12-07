package com.vocasmart.ai.usage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.vocasmart.ai.gateway.AiUsageListener;
import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.it.TestcontainersConfiguration;

/** {@link AiCostRecordingListener}: nơi duy nhất ghi chi phí của lời gọi AI không stream. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AiCostRecordingListenerIT {

	@Autowired
	AiUsageListener listener;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void setUp() {
		jdbc.update("delete from ai_cost_daily");
	}

	@Test
	void beanThatThayChoMacDinhKhongLamGi() {
		assertThat(listener).isInstanceOf(AiCostRecordingListener.class);
	}

	@Test
	void tachProviderVaModelTuKhoaVaCongDonVaoAiCostDaily() {
		listener.onUsage("groq/openai/gpt-oss-120b", new Usage(100, 40));
		listener.onUsage("groq/openai/gpt-oss-120b", new Usage(50, 10));
		assertThat(jdbc.queryForMap("""
				select input_tokens, output_tokens from ai_cost_daily
				where provider = 'groq' and model = 'openai/gpt-oss-120b'"""))
			.containsEntry("input_tokens", 150L)
			.containsEntry("output_tokens", 50L);
		assertThat(jdbc.queryForObject("select count(*) from ai_cost_daily", Integer.class)).isEqualTo(1);
	}

	@Test
	void khoaHongHoacNullBiBoQuaKhongNemLoi() {
		listener.onUsage(null, new Usage(1, 1));
		listener.onUsage("khongcodausplash", new Usage(1, 1));
		listener.onUsage("groq/", new Usage(1, 1));
		listener.onUsage("groq/m", null);
		assertThat(jdbc.queryForObject("select count(*) from ai_cost_daily", Integer.class)).isZero();
	}

}
