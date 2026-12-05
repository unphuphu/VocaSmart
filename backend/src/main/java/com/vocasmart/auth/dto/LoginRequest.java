package com.vocasmart.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Không kiểm tra định dạng tên ở đây: sai thì trả {@code INVALID_CREDENTIALS} như mọi lần đăng nhập sai. */
public record LoginRequest(@NotBlank @Size(max = 128) String username, @NotBlank @Size(max = 128) String password) {
}
