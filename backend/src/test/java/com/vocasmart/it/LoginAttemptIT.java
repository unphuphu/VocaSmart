package com.vocasmart.it;

import static com.vocasmart.it.RealCsrf.realCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.vocasmart.common.security.LoginAttemptService;

/** Giới hạn đăng nhập sai 5 lần / 15 phút theo tên đăng nhập (PRD 4.1, kiến trúc mục 6.1). */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, LoginAttemptIT.ClockOverride.class })
class LoginAttemptIT {

	private static final String PASSWORD = "matkhau123";

	private static final Instant START = Instant.parse("2026-12-05T02:00:00Z");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	MutableClock clock;

	@Autowired
	LoginAttemptService loginAttempts;

	@Autowired
	JdbcTemplate jdbc;

	private String username;

	@BeforeEach
	void setUp() throws Exception {
		clock.set(START);
		username = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
		mockMvc
			.perform(post("/api/v1/auth/register").with(realCsrf(mockMvc))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"displayName": "An", "username": "%s", "password": "%s"}""".formatted(username, PASSWORD)))
			.andExpect(status().isCreated());
	}

	@Test
	void sixthAttemptWithinFifteenMinutesIsBlockedEvenWithTheRightPassword() throws Exception {
		failTimes(username, 5);

		login(username, PASSWORD).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
			.andExpect(header().string("Retry-After", "900"));
	}

	@Test
	void loginWorksAgainFifteenMinutesAfterTheLock() throws Exception {
		failTimes(username, 5);
		clock.advance(Duration.ofMinutes(14).plusSeconds(59));
		login(username, PASSWORD).andExpect(status().isTooManyRequests())
			.andExpect(header().string("Retry-After", "1"));

		clock.advance(Duration.ofSeconds(1));
		login(username, PASSWORD).andExpect(status().isOk());
	}

	@Test
	void retryAfterCountsFromTheOldestOfTheLastFiveFailures() throws Exception {
		for (int i = 0; i < 5; i++) {
			login(username, "sai-mat-khau").andExpect(status().isUnauthorized());
			clock.advance(Duration.ofMinutes(1));
		}
		// Lần sai đầu lúc START, khóa tới START + 15 phút; bây giờ là START + 5 phút.
		login(username, PASSWORD).andExpect(status().isTooManyRequests())
			.andExpect(header().string("Retry-After", "600"));
	}

	@Test
	void failuresOlderThanTheWindowDoNotCount() throws Exception {
		failTimes(username, 4);
		clock.advance(Duration.ofMinutes(16));
		failTimes(username, 4);

		login(username, PASSWORD).andExpect(status().isOk());
	}

	@Test
	void successfulLoginResetsTheCount() throws Exception {
		failTimes(username, 4);
		login(username, PASSWORD).andExpect(status().isOk());
		failTimes(username, 4);

		login(username, "sai-mat-khau").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void usernameIsCountedCaseInsensitively() throws Exception {
		failTimes(username.toUpperCase(), 3);
		failTimes(" " + username + " ", 2);

		login(username, PASSWORD).andExpect(status().isTooManyRequests());
	}

	@Test
	void unknownUsernamesAreLockedTheSameWaySoNoAccountIsRevealed() throws Exception {
		String unknown = "khongton" + UUID.randomUUID().toString().substring(0, 8);
		failTimes(unknown, 5);

		login(unknown, PASSWORD).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
			.andExpect(header().string("Retry-After", "900"));
	}

	@Test
	void lockingOneUsernameDoesNotAffectAnother() throws Exception {
		failTimes(username, 5);
		String other = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);

		login(other, "sai-mat-khau").andExpect(status().isUnauthorized());
	}

	@Test
	void purgeDeletesAttemptsOlderThanSevenDays() throws Exception {
		String key = "purge" + UUID.randomUUID().toString().substring(0, 8);
		clock.set(START.minus(Duration.ofDays(8)));
		loginAttempts.record(key, false);
		clock.set(START.minus(Duration.ofDays(6)));
		loginAttempts.record(key, false);

		clock.set(START);
		loginAttempts.purgeOld();

		Integer remaining = jdbc.queryForObject("select count(*) from login_attempt where username_key = ?",
				Integer.class, key);
		assertThat(remaining).isEqualTo(1);
	}

	private void failTimes(String name, int times) throws Exception {
		for (int i = 0; i < times; i++) {
			login(name, "sai-mat-khau").andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
		}
	}

	private ResultActions login(String name, String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").with(realCsrf(mockMvc))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"username": "%s", "password": "%s"}""".formatted(name, password)));
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class ClockOverride {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock(START);
		}

	}

	/** Đồng hồ test chỉnh được giờ; thay bean {@code Clock} của ứng dụng. */
	static final class MutableClock extends Clock {

		private final AtomicReference<Instant> now;

		private final ZoneId zone;

		MutableClock(Instant start) {
			this(new AtomicReference<>(start), ZoneOffset.UTC);
		}

		private MutableClock(AtomicReference<Instant> now, ZoneId zone) {
			this.now = now;
			this.zone = zone;
		}

		void set(Instant instant) {
			now.set(instant);
		}

		void advance(Duration duration) {
			now.updateAndGet(current -> current.plus(duration));
		}

		@Override
		public Instant instant() {
			return now.get();
		}

		@Override
		public ZoneId getZone() {
			return zone;
		}

		/** Bản theo múi giờ khác vẫn dùng chung thời điểm, để {@code advance} có hiệu lực ở mọi nơi. */
		@Override
		public Clock withZone(ZoneId newZone) {
			return new MutableClock(now, newZone);
		}

	}

}
