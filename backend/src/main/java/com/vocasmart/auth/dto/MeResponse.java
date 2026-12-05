package com.vocasmart.auth.dto;

import java.time.LocalDate;

import com.vocasmart.common.config.FeatureProperties;
import com.vocasmart.user.Theme;

/**
 * {@code GET /auth/me} (kiến trúc mục 5.2). {@code today} là ngày theo múi giờ người dùng; {@code streak} tính đến
 * {@code today} (kiến trúc mục 7.3).
 */
public record MeResponse(String displayName, String initials, int dailyGoal, String timezone, Theme theme,
		int streak, LocalDate today, FeatureProperties features, boolean inviteRequired) {
}
