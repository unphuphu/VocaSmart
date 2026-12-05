package com.vocasmart.it;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/** Đồng hồ test chỉnh được giờ; khai báo làm bean {@code @Primary} để thay bean {@code Clock} của ứng dụng. */
public final class MutableClock extends Clock {

	private final AtomicReference<Instant> now;

	private final ZoneId zone;

	public MutableClock(Instant start) {
		this(new AtomicReference<>(start), ZoneOffset.UTC);
	}

	private MutableClock(AtomicReference<Instant> now, ZoneId zone) {
		this.now = now;
		this.zone = zone;
	}

	public void set(Instant instant) {
		now.set(instant);
	}

	public void advance(Duration duration) {
		now.updateAndGet(current -> current.plus(duration));
	}

	@Override
	public Instant instant() {
		return now.get();
	}

	@Override
	public ZoneId getZone() {
		return zone;
	}

	/** Bản theo múi giờ khác vẫn dùng chung thời điểm, để {@code advance} có hiệu lực ở mọi nơi. */
	@Override
	public Clock withZone(ZoneId newZone) {
		return new MutableClock(now, newZone);
	}

}
