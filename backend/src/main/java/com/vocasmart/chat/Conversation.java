package com.vocasmart.chat;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Hội thoại Chat AI của người dùng (kiến trúc mục 4.4). {@code messageCount} đếm cả tin USER và ASSISTANT, dùng để
 * chặn ở 100 tin (Q32). Xóa tài khoản thì PostgreSQL xóa theo ({@code ON DELETE CASCADE}).
 */
@Entity
@Table(name = "conversation")
public class Conversation {

	/** Số tin tối đa mỗi hội thoại, tính cả USER và ASSISTANT (Q32). */
	public static final int MAX_MESSAGES = 100;

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "topic_input", nullable = false, updatable = false)
	private String topicInput;

	@Column(name = "topic_en", nullable = false)
	private String topicEn;

	@Column(name = "topic_vi", nullable = false)
	private String topicVi;

	@Column(name = "character_name", nullable = false)
	private String characterName;

	@Column(name = "message_count", nullable = false)
	private int messageCount;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Conversation() {
	}

	public Conversation(UUID userId, String topicInput, String topicEn, String topicVi, String characterName,
			Instant now) {
		this.userId = userId;
		this.topicInput = topicInput;
		this.topicEn = topicEn;
		this.topicVi = topicVi;
		this.characterName = characterName;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** Còn chỗ để lưu thêm {@code count} tin không (Task 50 lưu tin USER và ASSISTANT theo cặp, {@code count = 2}). */
	public boolean hasRoomFor(int count) {
		return messageCount + count <= MAX_MESSAGES;
	}

	/** Ghi nhận đã lưu thêm {@code count} tin tại thời điểm {@code now}. */
	public void recordMessages(int count, Instant now) {
		this.messageCount += count;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public String getTopicInput() {
		return topicInput;
	}

	public String getTopicEn() {
		return topicEn;
	}

	public String getTopicVi() {
		return topicVi;
	}

	public String getCharacterName() {
		return characterName;
	}

	public int getMessageCount() {
		return messageCount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
