package com.vocasmart.grammar;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Khóa chính {@code (user_id, topic_id)} của {@link GrammarProgress}. */
@Embeddable
public record GrammarProgressId(@Column(name = "user_id") UUID userId,
		@Column(name = "topic_id") UUID topicId) implements Serializable {
}
