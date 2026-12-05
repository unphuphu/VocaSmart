package com.vocasmart.common.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;

/**
 * Giới hạn đăng nhập sai (PRD 4.1, kiến trúc mục 6.1): sai {@value #MAX_FAILURES} lần trong 15 phút theo
 * {@code lower(username)} thì khóa tên đó tới khi lần sai cũ nhất trong số đó ra khỏi cửa sổ 15 phút.
 * Đăng nhập đúng thì xóa đếm. Không giới hạn theo IP.
 */
@Service
public class LoginAttemptService {

	static final int MAX_FAILURES = 5;

	static final Duration WINDOW = Duration.ofMinutes(15);

	static final Duration RETENTION = Duration.ofDays(7);

	private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

	private final LoginAttemptRepository attempts;

	private final Clock clock;

	LoginAttemptService(LoginAttemptRepository attempts, Clock clock) {
		this.attempts = attempts;
		this.clock = clock;
	}

	/**
	 * Ném {@code TOO_MANY_ATTEMPTS} kèm thời gian chờ nếu tên đang bị khóa. Gọi trước khi kiểm tra mật khẩu, áp dụng
	 * cả với tên không tồn tại để không lộ tên nào có tài khoản.
	 */
	@Transactional(readOnly = true)
	public void checkAllowed(String usernameKey) {
		Instant now = clock.instant();
		List<Instant> failures = attempts.recentFailures(usernameKey, now.minus(WINDOW));
		if (failures.size() >= MAX_FAILURES) {
			Instant unlockAt = failures.get(MAX_FAILURES - 1).plus(WINDOW);
			throw new ApiException(ErrorCode.TOO_MANY_ATTEMPTS, Duration.between(now, unlockAt));
		}
	}

	/** Ghi trong transaction riêng để vẫn lưu khi lời gọi đăng nhập kết thúc bằng lỗi. */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void record(String usernameKey, boolean success) {
		attempts.save(new LoginAttempt(usernameKey, clock.instant(), success));
	}

	/** Xóa mọi lần thử của một tên đăng nhập, dùng khi xóa tài khoản để không còn dữ liệu của người đó. */
	@Transactional
	public void forget(String usernameKey) {
		attempts.deleteByKey(usernameKey);
	}

	/** Xóa bản ghi cũ hơn 7 ngày, chạy mỗi ngày lúc 03:15 UTC. */
	@Scheduled(cron = "0 15 3 * * *", zone = "UTC")
	@Transactional
	public void purgeOld() {
		int deleted = attempts.deleteOlderThan(clock.instant().minus(RETENTION));
		log.info("Đã xóa {} bản ghi login_attempt cũ", deleted);
	}

}
