package com.vocasmart.it;

import static com.vocasmart.it.RealCsrf.realCsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Để trống REGISTRATION_INVITE_CODE thì ai cũng đăng ký được (kiến trúc mục 6.1). */
@SpringBootTest(properties = "vocasmart.registration.invite-code=")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenRegistrationIT {

	@Autowired
	MockMvc mockMvc;

	@Test
	void registrationIsOpenWhenNoInviteCodeIsConfigured() throws Exception {
		mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(jsonPath("$.inviteRequired").value(false));
		mockMvc
			.perform(post("/api/v1/auth/register").with(realCsrf(mockMvc))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"displayName": "Bình", "username": "binh.open", "password": "matkhau123"}"""))
			.andExpect(status().isCreated());
	}

}
