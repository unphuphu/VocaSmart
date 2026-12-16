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

/** Một phiên ôn tập; danh sách từ được "chụp" vào {@link ReviewSessionItem} khi tạo (kiến trúc mục 7.7). */
@Entity
@Table(name = "review_session")
public class ReviewSession {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10, updatable = false)
	private ReviewMode mode;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15, updatable = false)
	private ReviewScope scope;

	@Column(name = "scope_category_id", updatable = false)
	private UUID scopeCategoryId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private SessionStatus status;

	@Column(name = "current_index", nullable = false)
	private int currentIndex;

	@Column(name = "started_at", nullable = false, updatable = false)
	private Instant startedAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@Column(name = "parent_session_id", updatable = false)
	private UUID parentSessionId;

	/** Buổi học của phạm vi {@code LESSON} (V9); null với phạm vi khác hoặc khi buổi đã bị xóa. */
	@Column(name = "scope_lesson_id", updatable = false)
	private UUID scopeLessonId;

	protected ReviewSession() {
	}

	ReviewSession(UUID userId, ReviewMode mode, ReviewScope scope, UUID scopeCategoryId, UUID parentSessionId,
			Instant now) {
		this.userId = userId;
		this.mode = mode;
		this.scope = scope;
		this.scopeCategoryId = scopeCategoryId;
		this.parentSessionId = parentSessionId;
		this.status = SessionStatus.IN_PROGRESS;
		this.startedAt = now;
	}

	ReviewSession(UUID userId, ReviewMode mode, ReviewScope scope, UUID scopeCategoryId, UUID scopeLessonId,
			UUID parentSessionId, Instant now) {
		this(userId, mode, scope, scopeCategoryId, parentSessionId, now);
		this.scopeLessonId = scopeLessonId;
	}

	public UUID getScopeLessonId() {
		return scopeLessonId;
	}

	/** Chuyển sang item ở vị trí {@code position}. */
	void moveTo(int position) {
		this.currentIndex = position;
	}

	void complete(Instant now) {
		this.status = SessionStatus.COMPLETED;
		this.completedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public ReviewMode getMode() {
		return mode;
	}

	public ReviewScope getScope() {
		return scope;
	}

	public UUID getScopeCategoryId() {
		return scopeCategoryId;
	}

	public SessionStatus getStatus() {
		return status;
	}

	public int getCurrentIndex() {
		return currentIndex;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	public UUID getParentSessionId() {
		return parentSessionId;
	}

	public boolean isFlashcard() {
		return mode == ReviewMode.FLASHCARD;
	}

}
