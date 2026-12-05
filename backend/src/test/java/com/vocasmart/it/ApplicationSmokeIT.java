package com.vocasmart.it;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApplicationSmokeIT {

	@Autowired
	MockMvc mockMvc;

	@Test
	void healthIsUpWithoutDetails() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.components").doesNotExist());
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
	void onlyHealthEndpointIsExposed() throws Exception {
		mockMvc.perform(get("/actuator/env").with(user("an"))).andExpect(status().isNotFound());
	}

	@Test
	void openApiIsDisabledOutsideDevProfile() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
	}

}
