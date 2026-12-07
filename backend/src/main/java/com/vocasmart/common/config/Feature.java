package com.vocasmart.common.config;

/** Tính năng v1.1 bật/tắt được bằng {@code vocasmart.features.*} (kiến trúc mục 3.4, Q21). */
public enum Feature {

	TRANSLATION, CHAT, SHADOWING;

	public boolean isEnabled(FeatureProperties features) {
		return switch (this) {
			case TRANSLATION -> features.translation();
			case CHAT -> features.chat();
			case SHADOWING -> features.shadowing();
		};
	}

}
