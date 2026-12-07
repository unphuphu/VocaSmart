package com.vocasmart.shadowing;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Một lần luyện xong bài Shadowing của người dùng (kiến trúc mục 4.4). Điểm là trung bình các câu đã luyện, do
 * backend tính (Q34). Không lưu âm thanh. Xóa tài khoản thì PostgreSQL xóa theo ({@code ON DELETE CASCADE}).
 */
@Entity
@Table(name = "shadowing_attempt")
public class ShadowingAttempt {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "lesson_id", nullable = false, updatable = false)
	private UUID lessonId;

	@Column(name = "pronunciation_score", nullable = false, updatable = false)
	private int pronunciationScore;

	@Column(name = "speed_score", nullable = false, updatable = false)
	private int speedScore;

	@Column(name = "total_score", nullable = false, updatable = false)
	private int totalScore;

	@Column(name = "sentences_practiced", nullable = false, updatable = false)
	private int sentencesPracticed;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected ShadowingAttempt() {
	}

	ShadowingAttempt(UUID userId, UUID lessonId, int pronunciationScore, int speedScore, int totalScore,
			int sentencesPracticed, Instant now) {
		this.userId = userId;
		this.lessonId = lessonId;
		this.pronunciationScore = pronunciationScore;
		this.speedScore = speedScore;
		this.totalScore = totalScore;
		this.sentencesPracticed = sentencesPracticed;
		this.createdAt = now;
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

	public int getPronunciationScore() {
		return pronunciationScore;
	}

	public int getSpeedScore() {
		return speedScore;
	}

	public int getTotalScore() {
		return totalScore;
	}

	public int getSentencesPracticed() {
		return sentencesPracticed;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
