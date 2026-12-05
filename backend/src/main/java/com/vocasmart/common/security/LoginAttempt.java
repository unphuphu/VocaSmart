package com.vocasmart.common.security;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Một lần đăng nhập, theo tên đăng nhập đã chuẩn hóa (kiến trúc mục 4.1, 6.1). Không liên kết tới tài khoản. */
@Entity
@Table(name = "login_attempt")
class LoginAttempt {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "username_key", nullable = false, length = 128)
	private String usernameKey;

	@Column(name = "attempted_at", nullable = false)
	private Instant attemptedAt;

	@Column(nullable = false)
	private boolean success;

	protected LoginAttempt() {
	}

	LoginAttempt(String usernameKey, Instant attemptedAt, boolean success) {
		this.usernameKey = usernameKey;
		this.attemptedAt = attemptedAt;
		this.success = success;
	}

}
