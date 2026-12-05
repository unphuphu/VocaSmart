package com.vocasmart.activity;

import java.time.ZoneId;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.time.UserTimeService;

/** Ghi ngày học (kiến trúc mục 7.5). Luôn chạy trong transaction của thao tác gây ra nó. */
@Service
public class ActivityService {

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

}
