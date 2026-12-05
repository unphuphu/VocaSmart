package com.vocasmart.auth;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.auth.dto.CsrfResponse;
import com.vocasmart.auth.dto.LoginRequest;
import com.vocasmart.auth.dto.MeResponse;
import com.vocasmart.auth.dto.RegisterRequest;
import com.vocasmart.common.security.CurrentUser;

/** Đăng xuất ({@code POST /api/v1/auth/logout}) do Spring Security xử lý, xem {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	private final AuthService authService;

	AuthController(AuthService authService) {
		this.authService = authService;
	}

	/** Cookie {@code XSRF-TOKEN} được {@code CsrfCookieFilter} ghi vào response này. */
	@GetMapping("/csrf")
	CsrfResponse csrf() {
		return new CsrfResponse(authService.inviteRequired());
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	MeResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest,
			HttpServletResponse httpResponse) {
		return authService.register(request, httpRequest, httpResponse);
	}

	@PostMapping("/login")
	MeResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest,
			HttpServletResponse httpResponse) {
		return authService.login(request, httpRequest, httpResponse);
	}

	@GetMapping("/me")
	MeResponse me(@CurrentUser UUID userId) {
		return authService.me(userId);
	}

}
