package com.vocasmart.activity;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.domain.streak.StreakCalculator;

/** Ghi ngày học (kiến trúc mục 7.5). Luôn chạy trong transaction của thao tác gây ra nó. */
@Service
public class ActivityService {

	/** Số ngày học gần nhất nạp để tính streak (kiến trúc mục 7.3). */
	static final int STREAK_LOOKBACK_DAYS = 400;

	private final StudyDayRepository studyDays;

	private final UserTimeService userTime;

	ActivityService(StudyDayRepository studyDays, UserTimeService userTime) {
		this.studyDays = studyDays;
		this.userTime = userTime;
	}

	/** Thêm một từ ⇒ {@code words_added + 1} cho "hôm nay" theo múi giờ người dùng. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void recordWordAdded(UUID userId, ZoneId zone) {
		studyDays.incrementWordsAdded(userId, userTime.today(zone));
	}

	/**
	 * Trả lời một câu ôn ⇒ {@code words_reviewed + 1}. Service chỉ gọi khi từ chưa được ôn trong hôm nay, nên mỗi từ
	 * được tính một lần mỗi ngày.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void recordWordReviewed(UUID userId, ZoneId zone) {
		studyDays.incrementWordsReviewed(userId, userTime.today(zone));
	}

	/**
	 * Hoàn thành một bài Shadowing ⇒ hôm nay là ngày học (PRD 4.10). Không đổi {@code words_added} và
	 * {@code words_reviewed}, nên tiến độ ngày (số từ đã ôn) không đổi.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void recordShadowingPracticed(UUID userId, ZoneId zone) {
		studyDays.markStudied(userId, userTime.today(zone));
	}

	/** Streak tính đến {@code today} (ngày theo múi giờ người dùng), nạp tối đa 400 ngày học gần nhất. */
	@Transactional(readOnly = true)
	public int currentStreak(UUID userId, LocalDate today) {
		return StreakCalculator.currentStreak(
				new TreeSet<>(studyDays.findRecentDays(userId, today, STREAK_LOOKBACK_DAYS)), today);
	}

}
