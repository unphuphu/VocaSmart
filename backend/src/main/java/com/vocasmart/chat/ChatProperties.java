package com.vocasmart.chat;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình Chat (kiến trúc 5.2, 8.4, PRD 4.6): 3 chủ đề gợi ý cố định {@code vocasmart.chat.suggested-topics} (không
 * khai báo thì dùng 3 chủ đề của thiết kế Stitch), {@code vocasmart.chat.max-concurrent-streams}, số stream SSE tối
 * đa cùng lúc trong một tiến trình (mặc định 20; vượt ⇒ {@code 503 AI_CAPACITY_EXHAUSTED} trước khi mở stream) và
 * {@code vocasmart.chat.stream-timeout}, thời gian tối đa của một stream (mặc định 60 giây, kiến trúc 8.4).
 */
@ConfigurationProperties("vocasmart.chat")
public record ChatProperties(List<SuggestedTopic> suggestedTopics, Integer maxConcurrentStreams,
		Duration streamTimeout) {

	static final List<SuggestedTopic> DEFAULT_TOPICS = List.of(
			new SuggestedTopic("Ordering coffee at a cafe", "Đặt đồ uống tại quán cà phê"),
			new SuggestedTopic("Job interview for a marketing role", "Phỏng vấn xin việc vị trí Marketing"),
			new SuggestedTopic("Checking in at an airport hotel", "Làm thủ tục nhận phòng khách sạn"));

	static final int DEFAULT_MAX_CONCURRENT_STREAMS = 20;

	static final Duration DEFAULT_STREAM_TIMEOUT = Duration.ofSeconds(60);

	public ChatProperties {
		suggestedTopics = suggestedTopics == null || suggestedTopics.isEmpty() ? DEFAULT_TOPICS
				: List.copyOf(suggestedTopics);
		maxConcurrentStreams = maxConcurrentStreams == null || maxConcurrentStreams < 1
				? DEFAULT_MAX_CONCURRENT_STREAMS : maxConcurrentStreams;
		streamTimeout = streamTimeout == null || streamTimeout.isNegative() || streamTimeout.isZero()
				? DEFAULT_STREAM_TIMEOUT : streamTimeout;
	}

	/** Một chủ đề gợi ý: tiếng Anh và nghĩa tiếng Việt. */
	public record SuggestedTopic(String en, String vi) {
	}

}
