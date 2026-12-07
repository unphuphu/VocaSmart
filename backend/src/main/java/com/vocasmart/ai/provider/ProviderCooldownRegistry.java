package com.vocasmart.ai.provider;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Trạng thái "bỏ qua" từng mục {@code provider/model} của chuỗi, lưu trong bộ nhớ (kiến trúc 8.6): Render chạy một
 * instance và khởi động lại thì thử lại từ đầu nên không cần bền vững. An toàn khi nhiều thread gọi cùng lúc.
 */
public class ProviderCooldownRegistry {

	/** Vì sao một mục bị bỏ qua; quyết định mã lỗi khi hết chuỗi (hạn mức ⇒ 503, còn lại ⇒ 502). */
	public enum Reason {

		QUOTA, ERROR

	}

	/** Đang bị bỏ qua tới {@code until} ({@code permanent}: tới khi khởi động lại, ví dụ sai key). */
	public record Cooldown(Instant until, Reason reason, boolean permanent) {
	}

	private final Clock clock;

	private final Map<String, Cooldown> cooldowns = new ConcurrentHashMap<>();

	private final Set<String> disabled = ConcurrentHashMap.newKeySet();

	public ProviderCooldownRegistry(Clock clock) {
		this.clock = clock;
	}

	/** Bỏ qua mục {@code key} tới {@code until}; nếu đang bỏ qua lâu hơn thì giữ mốc lâu hơn. */
	public void block(String key, Instant until, Reason reason) {
		Cooldown next = new Cooldown(until, reason, false);
		cooldowns.merge(key, next,
				(current, candidate) -> candidate.until().isAfter(current.until()) ? candidate : current);
	}

	/** Không thử lại mục này tới khi khởi động lại (401/403). */
	public void disable(String key) {
		disabled.add(key);
	}

	/** Trạng thái hiện tại của mục; rỗng nếu dùng được. Tự xóa mốc đã hết hạn. */
	public Optional<Cooldown> status(String key) {
		if (disabled.contains(key)) {
			return Optional.of(new Cooldown(Instant.MAX, Reason.ERROR, true));
		}
		Cooldown cooldown = cooldowns.get(key);
		if (cooldown == null) {
			return Optional.empty();
		}
		if (!clock.instant().isBefore(cooldown.until())) {
			cooldowns.remove(key, cooldown);
			return Optional.empty();
		}
		return Optional.of(cooldown);
	}

	public boolean isBlocked(String key) {
		return status(key).isPresent();
	}

	public Instant now() {
		return clock.instant();
	}

}
