package com.vocasmart.ai.gateway;

import java.util.List;

/**
 * Dữ liệu một lượt chat gửi cho AI (kiến trúc 8.4). Chỉ chứa bối cảnh hội thoại, không có {@code username},
 * {@code displayName}, {@code userId} (mục 8.7). {@code history} là cửa sổ tin gần nhất, đã bỏ các khối ẩn; người gọi
 * đảm bảo tin đầu là {@code USER}. {@code opening} là lời chào đầu của AI và {@code memo} là ghi nhớ hội thoại mới nhất
 * (Q58): hai thứ này đưa vào system prompt để AI không quên mạch hội thoại khi cửa sổ lịch sử đã trượt qua; có thể
 * {@code null}.
 */
public record ChatContext(String characterName, String topicEn, String opening, String memo, List<Turn> history,
		String userMessage) {

	public ChatContext {
		history = List.copyOf(history);
	}

	/** Không có lời chào đầu và ghi nhớ (test, hội thoại cũ). */
	public ChatContext(String characterName, String topicEn, List<Turn> history, String userMessage) {
		this(characterName, topicEn, null, null, history, userMessage);
	}

	public enum Role {

		USER, ASSISTANT

	}

	public record Turn(Role role, String content) {
	}

}
