package com.vocasmart.dashboard.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * {@code GET /dashboard} (kiến trúc mục 7.6). Mọi số tính từ dữ liệu của người gọi; "hôm nay" theo múi giờ người dùng.
 *
 * @param today ngày hiện tại theo múi giờ người dùng
 * @param dueToday số từ đến hạn trước 00:00 ngày mai
 * @param reviewedToday số từ khác nhau đã ôn hôm nay ({@code study_day.words_reviewed}, kiến trúc mục 7.5)
 * @param totalWords tổng số từ; {@code 0} ⇒ trạng thái trống cho người dùng mới (PRD 3.2)
 * @param sampleCard từ đến hạn sớm nhất; không có từ đến hạn ⇒ {@code null}
 * @param categories tối đa 3 danh mục nhiều từ cần ôn nhất
 */
public record DashboardResponse(String displayName, LocalDate today, long dueToday, long reviewedToday,
		int dailyGoal, long totalWords, long categoryCount, SampleCard sampleCard, List<DashboardCategory> categories,
		GrammarSummary grammar) {
}
