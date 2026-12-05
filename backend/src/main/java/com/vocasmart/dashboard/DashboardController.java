package com.vocasmart.dashboard;

import java.time.YearMonth;
import java.util.UUID;

import jakarta.validation.constraints.Pattern;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.dashboard.dto.CalendarResponse;
import com.vocasmart.dashboard.dto.DashboardResponse;

/** API Tổng quan (kiến trúc mục 5.2, 7.6; mô tả ở docs/API_DESCRIPTION.md). */
@RestController
@RequestMapping("/api/v1/dashboard")
class DashboardController {

	private final DashboardService dashboard;

	DashboardController(DashboardService dashboard) {
		this.dashboard = dashboard;
	}

	@GetMapping
	DashboardResponse overview(@CurrentUser UUID userId) {
		return dashboard.overview(userId);
	}

	/** {@code month} dạng {@code YYYY-MM} (tháng 01–12); bỏ trống ⇒ tháng hiện tại. Sai định dạng ⇒ 400. */
	@GetMapping("/calendar")
	CalendarResponse calendar(@CurrentUser UUID userId,
			@RequestParam(required = false) @Pattern(regexp = "[0-9]{4}-(0[1-9]|1[0-2])") String month) {
		return dashboard.calendar(userId, month == null ? null : YearMonth.parse(month));
	}

}
