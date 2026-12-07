package com.vocasmart.ai.gateway;

import java.util.List;

/**
 * Dữ liệu một lượt chat gửi cho AI (kiến trúc 8.4). Chỉ chứa bối cảnh hội thoại, không có {@code username},
 * {@code displayName}, {@code userId} (mục 8.7). {@code history} là cửa sổ tin gần nhất, đã bỏ khối gợi ý; người gọi
 * đảm bảo tin đầu là {@code USER}.
 */
public record ChatContext(String characterName, String topicEn, List<Turn> history, String userMessage) {

	public ChatContext {
		history = List.copyOf(history);
	}

	public enum Role {

		USER, ASSISTANT

	}

	public record Turn(Role role, String content) {
	}

}
