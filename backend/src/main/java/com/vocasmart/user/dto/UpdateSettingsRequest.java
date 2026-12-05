package com.vocasmart.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import com.vocasmart.user.Theme;

/**
 * {@code PATCH /users/me/settings}: mọi trường tùy chọn, trường vắng mặt hoặc {@code null} thì giữ nguyên. Giới hạn
 * theo kiến trúc mục 11; tên hiển thị được cắt khoảng trắng hai đầu trước khi kiểm tra.
 */
public record UpdateSettingsRequest(
		@Size(min = 1, max = 60) String displayName,
		@Min(1) @Max(200) Integer dailyGoal,
		@IanaTimezone String timezone,
		Theme theme) {

	public UpdateSettingsRequest {
		displayName = displayName == null ? null : displayName.trim();
	}

}
