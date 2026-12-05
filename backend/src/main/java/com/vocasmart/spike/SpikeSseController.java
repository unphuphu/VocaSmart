package com.vocasmart.spike;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * TẠM, chỉ cho spike Task 6: kiểm tra SSE đi qua rewrite của Vercel có hiện từng event không (kiến trúc mục 3.2).
 * Chỉ có khi đặt {@code SPIKE_SSE=true}; cần đăng nhập như mọi endpoint khác. Xóa sau khi spike xong.
 */
@RestController
@RequestMapping("/api/v1/spike")
@ConditionalOnBooleanProperty("vocasmart.spike.sse")
class SpikeSseController {

	private static final int EVENTS = 10;

	private static final Duration INTERVAL = Duration.ofMillis(500);

	private final Clock clock;

	SpikeSseController(Clock clock) {
		this.clock = clock;
	}

	@GetMapping(path = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	ResponseEntity<SseEmitter> sse() {
		SseEmitter emitter = new SseEmitter(Duration.ofSeconds(30).toMillis());
		Thread.ofVirtual().start(() -> {
			try {
				for (int i = 1; i <= EVENTS; i++) {
					emitter.send(SseEmitter.event().name("tick").data(i + " " + clock.instant()));
					Thread.sleep(INTERVAL);
				}
				emitter.complete();
			}
			catch (IOException | InterruptedException ex) {
				emitter.completeWithError(ex);
			}
		});
		// Nhắc proxy không gom response (Vercel/nginx).
		return ResponseEntity.ok().header("X-Accel-Buffering", "no").body(emitter);
	}

}
