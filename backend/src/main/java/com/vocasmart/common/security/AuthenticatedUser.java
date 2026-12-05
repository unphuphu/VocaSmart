package com.vocasmart.common.security;

import java.io.Serializable;
import java.util.UUID;

/**
 * Principal lưu trong phiên sau khi đăng nhập. Không chứa mật khẩu; được tuần tự hóa vào bảng Spring Session.
 */
public record AuthenticatedUser(UUID id, String username) implements Serializable {
}
