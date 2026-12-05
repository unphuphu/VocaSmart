package com.vocasmart.user;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfLogoutHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Component;

/**
 * Hủy phiên Spring Session của một người dùng (kiến trúc mục 6.1). Phiên được đánh chỉ mục theo
 * {@code AuthenticatedUser.getName()}, tức id người dùng.
 */
@Component
class UserSessions {

	private final FindByIndexNameSessionRepository<?> sessions;

	private final CsrfTokenRepository csrfTokenRepository;

	UserSessions(FindByIndexNameSessionRepository<?> sessions, CsrfTokenRepository csrfTokenRepository) {
		this.sessions = sessions;
		this.csrfTokenRepository = csrfTokenRepository;
	}

	/** Đổi mật khẩu: hủy mọi phiên của người dùng trừ phiên của request hiện tại. */
	void revokeOthers(UUID userId, HttpServletRequest request) {
		HttpSession current = request.getSession(false);
		String keep = current == null ? null : current.getId();
		for (String id : sessions.findByPrincipalName(userId.toString()).keySet()) {
			if (!id.equals(keep)) {
				sessions.deleteById(id);
			}
		}
	}

	/**
	 * Xóa tài khoản: đăng xuất request hiện tại giống {@code POST /auth/logout} (hủy phiên, xóa cookie {@code SESSION}
	 * và {@code XSRF-TOKEN}), rồi hủy mọi phiên còn lại trong DB.
	 */
	void revokeAll(UUID userId, HttpServletRequest request, HttpServletResponse response) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		new SecurityContextLogoutHandler().logout(request, response, authentication);
		new CsrfLogoutHandler(csrfTokenRepository).logout(request, response, authentication);
		for (String id : sessions.findByPrincipalName(userId.toString()).keySet()) {
			sessions.deleteById(id);
		}
	}

}
