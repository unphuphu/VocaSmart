package com.vocasmart.chat.dto;

import java.time.Instant;
import java.util.UUID;

import com.vocasmart.chat.Conversation;

public record ConversationSummary(UUID id, String topicEn, String topicVi, String characterName, int messageCount,
		Instant createdAt, Instant updatedAt) {

	public static ConversationSummary of(Conversation c) {
		return new ConversationSummary(c.getId(), c.getTopicEn(), c.getTopicVi(), c.getCharacterName(),
				c.getMessageCount(), c.getCreatedAt(), c.getUpdatedAt());
	}

}
