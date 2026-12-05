package com.vocasmart.review;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Một từ trong phiên ôn tập và kết quả trả lời của nó. Từ bị xóa thì item bị xóa theo ({@code ON DELETE CASCADE}). */
@Entity
@Table(name = "review_session_item")
public class ReviewSessionItem {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "session_id", nullable = false, updatable = false)
	private UUID sessionId;

	@Column(name = "word_id", nullable = false, updatable = false)
	private UUID wordId;

	@Column(nullable = false, updatable = false)
	private int position;

	@Column(name = "answer_text")
	private String answerText;

	@Enumerated(EnumType.STRING)
	@Column(name = "flashcard_rating", length = 15)
	private FlashcardRating flashcardRating;

	@Column(name = "is_correct")
	private Boolean correct;

	@Column(name = "answered_at")
	private Instant answeredAt;

	@Column(name = "box_before")
	private Short boxBefore;

	@Column(name = "box_after")
	private Short boxAfter;

	@Column(name = "was_due")
	private Boolean wasDue;

	protected ReviewSessionItem() {
	}

	ReviewSessionItem(UUID sessionId, UUID wordId, int position) {
		this.sessionId = sessionId;
		this.wordId = wordId;
		this.position = position;
	}

	void answer(String answerText, FlashcardRating rating, boolean correct, int boxBefore, int boxAfter,
			boolean wasDue, Instant now) {
		this.answerText = answerText;
		this.flashcardRating = rating;
		this.correct = correct;
		this.boxBefore = (short) boxBefore;
		this.boxAfter = (short) boxAfter;
		this.wasDue = wasDue;
		this.answeredAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getSessionId() {
		return sessionId;
	}

	public UUID getWordId() {
		return wordId;
	}

	public int getPosition() {
		return position;
	}

	public boolean isAnswered() {
		return answeredAt != null;
	}

}
