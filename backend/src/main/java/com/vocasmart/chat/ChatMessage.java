package com.vocasmart.chat;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Một tin nhắn trong hội thoại (kiến trúc mục 4.4). Bảng không có {@code user_id}: quyền sở hữu đi qua
 * {@link Conversation}, nên {@link ChatMessageRepository} luôn nối với hội thoại để lọc theo người dùng. Nội dung
 * (của người dùng lẫn AI) chỉ hiển thị dạng văn bản thuần.
 */
@Entity
@Table(name = "chat_message")
public class ChatMessage {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "conversation_id", nullable = false, updatable = false)
	private UUID conversationId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private ChatRole role;

	@Column(nullable = false, updatable = false)
	private String content;

	/** Mảng JSON các chuỗi gợi ý trả lời (tin ASSISTANT); {@code null} nếu không có. */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(updatable = false)
	private String suggestions;

	/**
	 * Lời sửa câu của AI cho tin USER (đối tượng JSON {@code {corrected, explanation}}, Q57); {@code null} nếu câu
	 * không có lỗi, với tin ASSISTANT và với tin cũ.
	 */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(updatable = false)
	private String correction;

	/** Tóm tắt hội thoại tới lượt này do AI tự viết (tin ASSISTANT, Q58); chỉ gửi lại cho AI, không trả cho FE. */
	@Column(updatable = false)
	private String memo;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected ChatMessage() {
	}

	public ChatMessage(UUID conversationId, ChatRole role, String content, String suggestions, Instant now) {
		this.conversationId = conversationId;
		this.role = role;
		this.content = content;
		this.suggestions = suggestions;
		this.createdAt = now;
	}

	/** Tin USER kèm lời sửa câu ({@code null} nếu không có lỗi). */
	public static ChatMessage user(UUID conversationId, String content, String correction, Instant now) {
		ChatMessage message = new ChatMessage(conversationId, ChatRole.USER, content, null, now);
		message.correction = correction;
		return message;
	}

	/** Tin ASSISTANT kèm gợi ý và ghi nhớ hội thoại ({@code null} nếu AI không viết). */
	public static ChatMessage assistant(UUID conversationId, String content, String suggestions, String memo,
			Instant now) {
		ChatMessage message = new ChatMessage(conversationId, ChatRole.ASSISTANT, content, suggestions, now);
		message.memo = memo;
		return message;
	}

	public UUID getId() {
		return id;
	}

	public UUID getConversationId() {
		return conversationId;
	}

	public ChatRole getRole() {
		return role;
	}

	public String getContent() {
		return content;
	}

	public String getSuggestions() {
		return suggestions;
	}

	public String getCorrection() {
		return correction;
	}

	public String getMemo() {
		return memo;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
