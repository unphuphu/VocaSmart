package com.vocasmart.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST /users/me/password}. Mật khẩu mới 8–128 ký tự (kiến trúc mục 11). */
public record ChangePasswordRequest(
		@NotNull @Size(max = 128) String currentPassword,
		@NotNull @Size(min = 8, max = 128) String newPassword) {

	/** Không để mật khẩu lọt vào log qua {@code toString()} mặc định của record. */
	@Override
	public String toString() {
		return "ChangePasswordRequest[***]";
	}

}
