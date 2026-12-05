package com.vocasmart.auth.dto;

import java.util.Locale;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Giới hạn theo kiến trúc mục 11. Tên đăng nhập được cắt khoảng trắng và đổi sang chữ thường trước khi kiểm tra, vì
 * tên không phân biệt hoa thường.
 */
public record RegisterRequest(
		@NotBlank @Size(max = 60) String displayName,
		@NotNull @Pattern(regexp = "^[a-z0-9._]{3,30}$") String username,
		@NotNull @Size(min = 8, max = 128) String password,
		@Size(max = 100) String inviteCode) {

	public RegisterRequest {
		displayName = displayName == null ? null : displayName.trim();
		username = username == null ? null : username.trim().toLowerCase(Locale.ROOT);
	}

}
