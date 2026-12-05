package com.vocasmart.dashboard.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * {@code GET /dashboard/calendar}: các ngày đã học trong tháng (ngày có dòng {@code study_day}, PRD 4.10) và "Ngày đã
 * vào học {studiedDays} / {totalDays} ngày" ({@code totalDays} = số ngày của tháng, kiến trúc mục 5.2).
 *
 * @param month tháng dạng {@code YYYY-MM}
 * @param today ngày hiện tại theo múi giờ người dùng (để đánh dấu "hôm nay" trên lịch)
 */
public record CalendarResponse(String month, LocalDate today, List<LocalDate> studiedDates, int studiedDays,
		int totalDays) {
}
