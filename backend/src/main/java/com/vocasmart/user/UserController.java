package com.vocasmart.user;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.auth.AuthService;
import com.vocasmart.auth.dto.MeResponse;
import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.user.dto.ChangePasswordRequest;
import com.vocasmart.user.dto.DeleteAccountRequest;
import com.vocasmart.user.dto.UpdateSettingsRequest;

/** Cài đặt tài khoản (kiến trúc mục 5.2, PRD 4.10). */
@RestController
@RequestMapping("/api/v1/users/me")
class UserController {

	private final UserService userService;

	private final UserSessions userSessions;

	private final AuthService authService;

	UserController(UserService userService, UserSessions userSessions, AuthService authService) {
		this.userService = userService;
		this.userSessions = userSessions;
		this.authService = authService;
	}

	/** Trả hồ sơ sau khi đổi, giống {@code GET /auth/me}. */
	@PatchMapping("/settings")
	MeResponse updateSettings(@CurrentUser UUID userId, @Valid @RequestBody UpdateSettingsRequest request) {
		userService.updateSettings(userId, request);
		return authService.me(userId);
	}

	@PostMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void changePassword(@CurrentUser UUID userId, @Valid @RequestBody ChangePasswordRequest request,
			HttpServletRequest httpRequest) {
		userService.changePassword(userId, request.currentPassword(), request.newPassword());
		userSessions.revokeOthers(userId, httpRequest);
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteAccount(@CurrentUser UUID userId, @Valid @RequestBody DeleteAccountRequest request,
			HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		userService.deleteAccount(userId, request.password());
		userSessions.revokeAll(userId, httpRequest, httpResponse);
	}

}
