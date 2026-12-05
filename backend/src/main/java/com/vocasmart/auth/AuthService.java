package com.vocasmart.auth;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.activity.ActivityService;
import com.vocasmart.auth.dto.LoginRequest;
import com.vocasmart.auth.dto.MeResponse;
import com.vocasmart.auth.dto.RegisterRequest;
import com.vocasmart.common.config.FeatureProperties;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.security.AccountDetails;
import com.vocasmart.common.security.AuthenticatedUser;
import com.vocasmart.common.security.LoginAttemptService;
import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;

@Service
public class AuthService {

	private final AppUserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final AuthenticationManager authenticationManager;

	private final SessionAuthenticationStrategy sessionStrategy;

	private final SecurityContextRepository securityContextRepository;

	private final RegistrationProperties registration;

	private final FeatureProperties features;

	private final UserTimeService userTime;

	private final Clock clock;

	private final LoginAttemptService loginAttempts;

	private final ActivityService activity;

	private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

	AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
			SessionAuthenticationStrategy sessionStrategy, SecurityContextRepository securityContextRepository,
			RegistrationProperties registration, FeatureProperties features, UserTimeService userTime, Clock clock,
			LoginAttemptService loginAttempts, ActivityService activity) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.authenticationManager = authenticationManager;
		this.sessionStrategy = sessionStrategy;
		this.securityContextRepository = securityContextRepository;
		this.registration = registration;
		this.features = features;
		this.userTime = userTime;
		this.clock = clock;
		this.loginAttempts = loginAttempts;
		this.activity = activity;
	}

	public boolean inviteRequired() {
		return registration.inviteRequired();
	}

	@Transactional
	public MeResponse register(RegisterRequest request, HttpServletRequest httpRequest,
			HttpServletResponse httpResponse) {
		if (!registration.matchesInvite(request.inviteCode())) {
			throw new ApiException(ErrorCode.INVITE_CODE_INVALID);
		}
		if (users.existsByUsername(request.username())) {
			throw new ApiException(ErrorCode.USERNAME_TAKEN);
		}
		AppUser user;
		try {
			user = users.saveAndFlush(new AppUser(request.username(), request.displayName(),
					passwordEncoder.encode(request.password()), clock.instant()));
		}
		catch (DataIntegrityViolationException ex) {
			// Hai yêu cầu đăng ký cùng tên chạy song song: unique index lower(username) chặn yêu cầu thứ hai.
			throw new ApiException(ErrorCode.USERNAME_TAKEN);
		}
		startSession(new AuthenticatedUser(user.getId(), user.getUsername()), httpRequest, httpResponse);
		return toMe(user);
	}

	/**
	 * Không bọc trong transaction: mỗi lần thử được ghi riêng ({@link LoginAttemptService#record}) để vẫn lưu khi
	 * đăng nhập sai. Tên đang bị khóa thì dừng trước khi kiểm tra mật khẩu (kiến trúc mục 6.1).
	 */
	public MeResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		String username = request.username().trim().toLowerCase(Locale.ROOT);
		loginAttempts.checkAllowed(username);
		Authentication result;
		try {
			result = authenticationManager
				.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, request.password()));
		}
		catch (AuthenticationException ex) {
			loginAttempts.record(username, false);
			throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
		}
		loginAttempts.record(username, true);
		AccountDetails account = (AccountDetails) result.getPrincipal();
		startSession(new AuthenticatedUser(account.id(), account.getUsername()), httpRequest, httpResponse);
		return me(account.id());
	}

	@Transactional(readOnly = true)
	public MeResponse me(UUID userId) {
		AppUser user = users.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
		return toMe(user);
	}

	/**
	 * Đổi session ID, tạo token CSRF mới rồi lưu {@code SecurityContext} vào phiên (kiến trúc mục 6.1, 6.2).
	 */
	private void startSession(AuthenticatedUser principal, HttpServletRequest request, HttpServletResponse response) {
		Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of());
		sessionStrategy.onAuthentication(authentication, request, response);

		SecurityContext context = contextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		contextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);
	}

	private MeResponse toMe(AppUser user) {
		LocalDate today = userTime.today(user.zone());
		return new MeResponse(user.getDisplayName(), initials(user.getDisplayName()), user.getDailyGoal(),
				user.getTimezone(), user.getTheme(), activity.currentStreak(user.getId(), today), today, features,
				registration.inviteRequired());
	}

	/** Chữ cái đầu của từ đầu và từ cuối trong tên, ví dụ "Nguyễn Văn An" thành "NA". */
	static String initials(String displayName) {
		String[] words = displayName.trim().split("\\s+");
		String first = firstCharacter(words[0]);
		String last = words.length > 1 ? firstCharacter(words[words.length - 1]) : "";
		return (first + last).toUpperCase(Locale.ROOT);
	}

	/** Lấy theo code point để không cắt đôi ký tự ngoài BMP (ví dụ emoji). */
	private static String firstCharacter(String word) {
		return new String(Character.toChars(word.codePointAt(0)));
	}

}
