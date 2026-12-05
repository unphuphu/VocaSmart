package com.vocasmart.auth.dto;

import java.time.LocalDate;

import com.vocasmart.common.config.FeatureProperties;
import com.vocasmart.user.Theme;

/** {@code GET /auth/me} (kiến trúc mục 5.2). {@code streak} được thêm ở Task 26. */
public record MeResponse(String displayName, String initials, int dailyGoal, String timezone, Theme theme,
		LocalDate today, FeatureProperties features, boolean inviteRequired) {
}
