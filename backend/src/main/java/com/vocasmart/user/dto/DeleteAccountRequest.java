package com.vocasmart.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code DELETE /users/me}: nhập lại mật khẩu để xác nhận. */
public record DeleteAccountRequest(@NotNull @Size(max = 128) String password) {

	/** Không để mật khẩu lọt vào log qua {@code toString()} mặc định của record. */
	@Override
	public String toString() {
		return "DeleteAccountRequest[***]";
	}

}
