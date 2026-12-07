package com.vocasmart.ai.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.it.MutableClock;
import com.vocasmart.it.TestAccounts;
import com.vocasmart.it.TestAccounts.Account;
import com.vocasmart.it.TestcontainersConfiguration;

/**
 * Hạn mức AI theo người dùng (kiến trúc mục 8.3): trần 100 lượt chat và 100 lượt dịch mỗi ngày, hoàn lượt, ngày mới
 * theo múi giờ người dùng, hai request song song không vượt trần, cách ly A/B.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, AiQuotaIT.ClockOverride.class })
class AiQuotaIT {

	private static final ZoneId HCM = ZoneId.of("Asia/Ho_Chi_Minh");

	private static final ZoneId LA = ZoneId.of("America/Los_Angeles");

	/** 09:00 ngày 05/12/2026 giờ Việt Nam. */
	private static final Instant START = Instant.parse("2026-12-05T02:00:00Z");

	private static final LocalDate TODAY = LocalDate.parse("2026-12-05");

	@Autowired
	AiQuotaService quota;

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	private Account a;

	private Account b;

	@BeforeEach
	void setUp() throws Exception {
		clock.set(START);
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
	}

	@Test
	void hundredChatsPassAndTheHundredAndFirstIsBlocked() {
		for (int i = 1; i <= 100; i++) {
			AiQuotaTicket ticket = quota.acquire(a.id(), HCM, AiQuotaKind.CHAT);
			assertThat(ticket.used()).isEqualTo(i);
			assertThat(ticket.remaining()).isEqualTo(100 - i);
		}
		assertQuotaExceeded(() -> quota.acquire(a.id(), HCM, AiQuotaKind.CHAT));
		assertThat(chatCount(a, TODAY)).isEqualTo(100);
	}

	@Test
	void chatAndTranslateHaveSeparateCounters() {
		fill(a, HCM, AiQuotaKind.CHAT);
		AiQuotaTicket translate = quota.acquire(a.id(), HCM, AiQuotaKind.TRANSLATE);
		assertThat(translate.used()).isEqualTo(1);
		for (int i = 1; i < 100; i++) {
			quota.acquire(a.id(), HCM, AiQuotaKind.TRANSLATE);
		}
		assertQuotaExceeded(() -> quota.acquire(a.id(), HCM, AiQuotaKind.TRANSLATE));
		assertQuotaExceeded(() -> quota.acquire(a.id(), HCM, AiQuotaKind.CHAT));
	}

	@Test
	void refundGivesTheSlotBackAndNeverGoesNegative() {
		AiQuotaTicket ticket = quota.acquire(a.id(), HCM, AiQuotaKind.CHAT);
		quota.refund(ticket);
		assertThat(chatCount(a, TODAY)).isZero();
		quota.refund(ticket);
		assertThat(chatCount(a, TODAY)).isZero();

		AiQuotaTicket translate = quota.acquire(a.id(), HCM, AiQuotaKind.TRANSLATE);
		quota.refund(translate);
		quota.refund(translate);
		assertThat(jdbc.queryForObject("select translate_count from ai_usage_daily where user_id = ? and day = ?",
				Integer.class, a.id(), TODAY)).isZero();
	}

	@Test
	void refundReopensAFullDay() {
		AiQuotaTicket last = null;
		for (int i = 0; i < 100; i++) {
			last = quota.acquire(a.id(), HCM, AiQuotaKind.CHAT);
		}
		assertQuotaExceeded(() -> quota.acquire(a.id(), HCM, AiQuotaKind.CHAT));
		quota.refund(last);
		assertThat(quota.acquire(a.id(), HCM, AiQuotaKind.CHAT).used()).isEqualTo(100);
	}

	@Test
	void newDayStartsAtLocalMidnightOfTheUserTimezone() {
		// 23:30 ngày 05/12 giờ Việt Nam = 16:30 UTC.
		clock.set(Instant.parse("2026-12-05T16:30:00Z"));
		fill(a, HCM, AiQuotaKind.CHAT);
		assertQuotaExceeded(() -> quota.acquire(a.id(), HCM, AiQuotaKind.CHAT));

		// Cùng thời điểm, người dùng ở Los Angeles (08:30 ngày 05/12) có ngày riêng, chưa dùng gì.
		assertThat(quota.acquire(b.id(), LA, AiQuotaKind.CHAT).day()).isEqualTo(TODAY);

		// 00:30 ngày 06/12 giờ Việt Nam = 17:30 UTC: ngày mới, hạn mức mới dù UTC vẫn là 05/12.
		clock.set(Instant.parse("2026-12-05T17:30:00Z"));
		AiQuotaTicket next = quota.acquire(a.id(), HCM, AiQuotaKind.CHAT);
		assertThat(next.day()).isEqualTo(LocalDate.parse("2026-12-06"));
		assertThat(next.used()).isEqualTo(1);
		assertThat(chatCount(a, TODAY)).isEqualTo(100);
	}

	@Test
	void anotherTimezoneKeepsTheSameDayAtTheSameInstant() {
		clock.set(Instant.parse("2026-12-05T16:30:00Z"));
		fill(a, LA, AiQuotaKind.CHAT);
		clock.set(Instant.parse("2026-12-05T17:30:00Z"));
		// Ở Los Angeles vẫn là ngày 05/12 (09:30) nên vẫn hết lượt.
		assertQuotaExceeded(() -> quota.acquire(a.id(), LA, AiQuotaKind.CHAT));
	}

	@Test
	void refundTargetsTheDayOfTheTicketAcrossMidnight() {
		clock.set(Instant.parse("2026-12-05T16:59:00Z"));
		AiQuotaTicket ticket = quota.acquire(a.id(), HCM, AiQuotaKind.CHAT);
		clock.set(Instant.parse("2026-12-05T17:01:00Z"));
		quota.refund(ticket);
		assertThat(chatCount(a, TODAY)).isZero();
	}

	@Test
	void usersAreIsolated() {
		fill(a, HCM, AiQuotaKind.CHAT);
		assertQuotaExceeded(() -> quota.acquire(a.id(), HCM, AiQuotaKind.CHAT));
		assertThat(quota.acquire(b.id(), HCM, AiQuotaKind.CHAT).used()).isEqualTo(1);
		quota.refund(quota.acquire(b.id(), HCM, AiQuotaKind.CHAT));
		assertThat(chatCount(a, TODAY)).isEqualTo(100);
		assertThat(chatCount(b, TODAY)).isEqualTo(1);
	}

	@Test
	void twoParallelRequestsWithOneSlotLeftLetExactlyOnePass() throws Exception {
		jdbc.update("insert into ai_usage_daily (user_id, day, chat_count) values (?, ?, 99)", a.id(), TODAY);
		assertThat(race(2, 2, a)).isEqualTo(1);
		assertThat(chatCount(a, TODAY)).isEqualTo(100);
	}

	@Test
	void manyParallelRequestsNeverExceedTheLimit() throws Exception {
		assertThat(race(8, 160, a)).isEqualTo(100);
		assertThat(chatCount(a, TODAY)).isEqualTo(100);
	}

	/** Chạy {@code attempts} lượt acquire chat đồng loạt trên {@code threads} luồng; trả số lượt thành công. */
	private int race(int threads, int attempts, Account account) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			CountDownLatch start = new CountDownLatch(1);
			AtomicInteger passed = new AtomicInteger();
			List<Future<?>> futures = new ArrayList<>();
			for (int i = 0; i < attempts; i++) {
				Callable<Void> task = () -> {
					start.await();
					try {
						quota.acquire(account.id(), HCM, AiQuotaKind.CHAT);
						passed.incrementAndGet();
					}
					catch (ApiException ex) {
						assertThat(ex.code()).isEqualTo(ErrorCode.AI_QUOTA_EXCEEDED);
					}
					return null;
				};
				futures.add(pool.submit(task));
			}
			start.countDown();
			for (Future<?> future : futures) {
				future.get();
			}
			return passed.get();
		}
		finally {
			pool.shutdownNow();
		}
	}

	private void fill(Account account, ZoneId zone, AiQuotaKind kind) {
		for (int i = 0; i < 100; i++) {
			quota.acquire(account.id(), zone, kind);
		}
	}

	private int chatCount(Account account, LocalDate day) {
		return countOf(account.id(), day);
	}

	private int countOf(UUID userId, LocalDate day) {
		List<Integer> rows = jdbc.queryForList("select chat_count from ai_usage_daily where user_id = ? and day = ?",
				Integer.class, userId, day);
		return rows.isEmpty() ? 0 : rows.get(0);
	}

	private static void assertQuotaExceeded(Runnable action) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(ErrorCode.AI_QUOTA_EXCEEDED));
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
