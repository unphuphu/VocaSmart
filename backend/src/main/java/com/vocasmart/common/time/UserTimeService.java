package com.vocasmart.common.time;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Service;

/**
 * "Hôm nay" theo múi giờ người dùng (kiến trúc mục 10). Server chạy UTC; mọi mốc ngày tính từ {@code Clock}.
 */
@Service
public class UserTimeService {

	private final Clock clock;

	public UserTimeService(Clock clock) {
		this.clock = clock;
	}

	public LocalDate today(ZoneId zone) {
		return LocalDate.now(clock.withZone(zone));
	}

	/** Thời điểm bắt đầu ngày {@code date} ở múi giờ {@code zone}. */
	public Instant startOfDay(LocalDate date, ZoneId zone) {
		return date.atStartOfDay(zone).toInstant();
	}

	public Instant startOfToday(ZoneId zone) {
		return startOfDay(today(zone), zone);
	}

	/** "Đến hạn hôm nay" nghĩa là {@code next_review_at < startOfTomorrow} (kiến trúc mục 4.5). */
	public Instant startOfTomorrow(ZoneId zone) {
		return startOfDay(today(zone).plusDays(1), zone);
	}

}
