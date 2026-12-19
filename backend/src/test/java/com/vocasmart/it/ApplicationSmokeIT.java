package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApplicationSmokeIT {

	private static final String UUID_REGEX = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	ApplicationContext context;

	@Test
	void healthIsUpWithoutDetails() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.components").doesNotExist());
	}

	/** Q62: health check của Render không chờ kết nối database (chờ pool quá 5 giây làm Render khởi động lại instance). */
	@Test
	void healthDoesNotCheckDatabase() {
		assertThat(context.getEnvironment().getProperty("management.health.db.enabled")).isEqualTo("false");
		assertThat(context.containsBean("dbHealthContributor")).isFalse();
		assertThat(context.containsBean("dbHealthIndicator")).isFalse();
	}

	@Test
	void everyResponseIsNoStore() throws Exception {
		mockMvc.perform(get("/actuator/health")).andExpect(header().string("Cache-Control", "no-store"));
		mockMvc.perform(get("/khong-ton-tai")).andExpect(header().string("Cache-Control", "no-store"));
		mockMvc.perform(get("/khong-ton-tai").with(user("an")))
			.andExpect(status().isNotFound())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void everyResponseCarriesRequestId() throws Exception {
		mockMvc.perform(get("/actuator/health")).andExpect(header().string("X-Request-Id", matchesPattern(UUID_REGEX)));
		mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized())
			.andExpect(header().string("X-Request-Id", matchesPattern(UUID_REGEX)));
		mockMvc.perform(get("/actuator/health").header("X-Request-Id", "vercel-abc123"))
			.andExpect(header().string("X-Request-Id", "vercel-abc123"));
	}

	@Test
	void onlyHealthEndpointIsExposed() throws Exception {
		mockMvc.perform(get("/actuator/env").with(user("an"))).andExpect(status().isNotFound());
	}

	@Test
	void openApiIsDisabledOutsideDevProfile() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
	}

}
