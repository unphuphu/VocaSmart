package com.vocasmart.auth.dto;

/** {@code GET /auth/csrf}: màn Đăng ký cần biết có ô Mã mời hay không trước khi đăng nhập. */
public record CsrfResponse(boolean inviteRequired) {
}
