package com.vocasmart.common.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Service;

/** "Hôm nay" luôn theo múi giờ của người dùng, không theo máy chủ hay trình duyệt (kiến trúc mục 10). */
@Service
public class UserTimeService {

	private final Clock clock;

	public UserTimeService(Clock clock) {
		this.clock = clock;
	}

	public LocalDate today(ZoneId zone) {
		return LocalDate.now(clock.withZone(zone));
	}

}
