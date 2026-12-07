package com.vocasmart.ai.config;

/** Cấu hình AI sai khi khởi động (kiến trúc 8.2, Q12): ứng dụng dừng với thông báo rõ ràng. */
public class AiConfigurationException extends IllegalStateException {

	public AiConfigurationException(String message) {
		super(message);
	}

}
