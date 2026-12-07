package com.vocasmart.chat;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình Chat (kiến trúc 5.2, PRD 4.6): 3 chủ đề gợi ý cố định {@code vocasmart.chat.suggested-topics}. Không khai
 * báo thì dùng 3 chủ đề của thiết kế Stitch.
 */
@ConfigurationProperties("vocasmart.chat")
public record ChatProperties(List<SuggestedTopic> suggestedTopics) {

	static final List<SuggestedTopic> DEFAULT_TOPICS = List.of(
			new SuggestedTopic("Ordering coffee at a cafe", "Đặt đồ uống tại quán cà phê"),
			new SuggestedTopic("Job interview for a marketing role", "Phỏng vấn xin việc vị trí Marketing"),
			new SuggestedTopic("Checking in at an airport hotel", "Làm thủ tục nhận phòng khách sạn"));

	public ChatProperties {
		suggestedTopics = suggestedTopics == null || suggestedTopics.isEmpty() ? DEFAULT_TOPICS
				: List.copyOf(suggestedTopics);
	}

	/** Một chủ đề gợi ý: tiếng Anh và nghĩa tiếng Việt. */
	public record SuggestedTopic(String en, String vi) {
	}

}
