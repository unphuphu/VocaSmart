package com.vocasmart.user;

import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.security.LoginAttemptService;
import com.vocasmart.user.dto.UpdateSettingsRequest;

/**
 * Cài đặt, đổi mật khẩu, xóa tài khoản (PRD 4.10, kiến trúc mục 5.2). Hủy phiên do {@link UserSessions} làm sau khi
 * transaction ở đây đã commit.
 */
@Service
public class UserService {

	private static final Logger log = LoggerFactory.getLogger(UserService.class);

	private final AppUserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final LoginAttemptService loginAttempts;

	UserService(AppUserRepository users, PasswordEncoder passwordEncoder, LoginAttemptService loginAttempts) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.loginAttempts = loginAttempts;
	}

	/** Chỉ đổi các trường được gửi (khác {@code null}). */
	@Transactional
	public void updateSettings(UUID userId, UpdateSettingsRequest request) {
		AppUser user = load(userId);
		if (request.displayName() != null) {
			user.changeDisplayName(request.displayName());
		}
		if (request.dailyGoal() != null) {
			user.changeDailyGoal(request.dailyGoal());
		}
		if (request.timezone() != null) {
			user.changeTimezone(request.timezone());
		}
		if (request.theme() != null) {
			user.changeTheme(request.theme());
		}
	}

	@Transactional
	public void changePassword(UUID userId, String currentPassword, String newPassword) {
		AppUser user = load(userId);
		requirePassword(user, currentPassword, "currentPassword");
		user.changePasswordHash(passwordEncoder.encode(newPassword));
	}

	/**
	 * Sai mật khẩu thì không xóa gì. Đúng thì xóa dòng {@code app_user} (các bảng dữ liệu người dùng xóa theo
	 * {@code ON DELETE CASCADE}) và các lần thử đăng nhập theo tên đăng nhập.
	 */
	@Transactional
	public void deleteAccount(UUID userId, String password) {
		AppUser user = load(userId);
		requirePassword(user, password, "password");
		loginAttempts.forget(user.getUsername());
		users.deleteAccount(userId);
		log.info("Đã xóa tài khoản {}", userId);
	}

	private AppUser load(UUID userId) {
		return users.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
	}

	/** Sai mật khẩu ⇒ {@code 400 VALIDATION_ERROR} với {@code errors.<field> = "Incorrect"}. */
	private void requirePassword(AppUser user, String rawPassword, String field) {
		if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
			throw new ApiException(ErrorCode.VALIDATION_ERROR, Map.of("errors", Map.of(field, "Incorrect")));
		}
	}

}
