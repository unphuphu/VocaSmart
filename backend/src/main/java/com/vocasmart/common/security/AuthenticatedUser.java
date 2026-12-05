package com.vocasmart.common.security;

import java.io.Serializable;
import java.util.UUID;

import org.springframework.security.core.AuthenticatedPrincipal;

/**
 * Principal lưu trong phiên sau khi đăng nhập. Không chứa mật khẩu; được tuần tự hóa vào bảng Spring Session.
 * <p>
 * {@link #getName()} là id người dùng: Spring Session JDBC ghi giá trị này vào cột {@code PRINCIPAL_NAME} để tìm mọi
 * phiên của một người khi đổi mật khẩu hoặc xóa tài khoản ({@code FindByIndexNameSessionRepository}, kiến trúc
 * mục 6.1). Dùng id thay vì tên đăng nhập để không lưu tên đăng nhập vào chỉ mục phiên.
 */
public record AuthenticatedUser(UUID id, String username) implements AuthenticatedPrincipal, Serializable {

	@Override
	public String getName() {
		return id.toString();
	}

}
