package com.vocasmart.domain.streak;

import java.time.LocalDate;
import java.util.SortedSet;

/**
 * Streak (PRD 4.10, kiến trúc mục 7.3). Hàm thuần, chỉ dùng JDK; "hôm nay" theo múi giờ người dùng truyền qua tham
 * số.
 */
public final class StreakCalculator {

	private StreakCalculator() {
	}

	/**
	 * Số ngày học liên tiếp: hôm nay có học thì đếm lùi từ hôm nay; nếu không mà hôm qua có học thì đếm lùi từ hôm
	 * qua; ngược lại là 0. Ngày sau {@code today} (nếu có, ví dụ do đổi múi giờ) bị bỏ qua.
	 */
	public static int currentStreak(SortedSet<LocalDate> studyDays, LocalDate today) {
		LocalDate day;
		if (studyDays.contains(today)) {
			day = today;
		}
		else if (studyDays.contains(today.minusDays(1))) {
			day = today.minusDays(1);
		}
		else {
			return 0;
		}
		int streak = 0;
		while (studyDays.contains(day)) {
			streak++;
			day = day.minusDays(1);
		}
		return streak;
	}

}
