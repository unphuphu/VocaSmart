package com.vocasmart.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Mã mời đăng ký (kiến trúc mục 6.1). Để trống thì ai cũng đăng ký được.
 */
@ConfigurationProperties("vocasmart.registration")
record RegistrationProperties(String inviteCode) {

	boolean inviteRequired() {
		return inviteCode != null && !inviteCode.isBlank();
	}

	/** So khớp với thời gian không đổi; băm trước để độ dài mã cũng không lộ qua thời gian so sánh. */
	boolean matchesInvite(String candidate) {
		if (!inviteRequired()) {
			return true;
		}
		if (candidate == null) {
			return false;
		}
		return MessageDigest.isEqual(sha256(inviteCode), sha256(candidate.trim()));
	}

	private static byte[] sha256(String value) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
