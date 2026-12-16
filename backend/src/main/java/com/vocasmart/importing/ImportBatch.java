package com.vocasmart.importing;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Một lần nhập file {@code vocasmart-import} (kiến trúc mục 4.4, Q60, V9). Dùng cho lịch sử nhập, cảnh báo "File này đã
 * nhập" (so {@code contentHash}) và hoàn tác: từ và cấu trúc do lần nhập tạo có {@code import_batch_id} trỏ về đây.
 */
@Entity
@Table(name = "import_batch")
public class ImportBatch {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "lesson_id")
	private UUID lessonId;

	@Column(length = 30, updatable = false)
	private String source;

	/** SHA-256 (hex, 64 ký tự) của JSON đã chuẩn hóa. */
	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(name = "content_hash", nullable = false, length = 64, updatable = false)
	private String contentHash;

	@Column(name = "words_created", nullable = false)
	private int wordsCreated;

	@Column(name = "words_updated", nullable = false)
	private int wordsUpdated;

	@Column(name = "grammar_created", nullable = false)
	private int grammarCreated;

	@Column(nullable = false)
	private int skipped;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected ImportBatch() {
	}

	public ImportBatch(UUID userId, UUID lessonId, String source, String contentHash, Instant now) {
		this.userId = userId;
		this.lessonId = lessonId;
		this.source = source;
		this.contentHash = contentHash;
		this.createdAt = now;
	}

	public void recordCounts(int wordsCreated, int wordsUpdated, int grammarCreated, int skipped) {
		this.wordsCreated = wordsCreated;
		this.wordsUpdated = wordsUpdated;
		this.grammarCreated = grammarCreated;
		this.skipped = skipped;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public UUID getLessonId() {
		return lessonId;
	}

	public String getSource() {
		return source;
	}

	public String getContentHash() {
		return contentHash;
	}

	public int getWordsCreated() {
		return wordsCreated;
	}

	public int getWordsUpdated() {
		return wordsUpdated;
	}

	public int getGrammarCreated() {
		return grammarCreated;
	}

	public int getSkipped() {
		return skipped;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
