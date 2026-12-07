package com.vocasmart.chat.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.vocasmart.chat.Conversation;

/** Hội thoại kèm toàn bộ tin nhắn theo thứ tự cũ trước. */
public record ConversationDetail(UUID id, String topicEn, String topicVi, String characterName, int messageCount,
		Instant createdAt, Instant updatedAt, List<ChatMessageResponse> messages) {

	public static ConversationDetail of(Conversation c, List<ChatMessageResponse> messages) {
		return new ConversationDetail(c.getId(), c.getTopicEn(), c.getTopicVi(), c.getCharacterName(),
				c.getMessageCount(), c.getCreatedAt(), c.getUpdatedAt(), messages);
	}

}
