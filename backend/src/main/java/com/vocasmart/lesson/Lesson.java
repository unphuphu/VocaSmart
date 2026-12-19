package com.vocasmart.lesson;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Một buổi học của lộ trình, tạo khi nhập file {@code vocasmart-import} (kiến trúc mục 4.4, Q60, V9).
 * <p>
 * Số buổi là thứ tự trong lộ trình, không phải ngày lịch. Mỗi người có tối đa một bài cho mỗi số buổi; nhập lại cùng
 * buổi thì gộp vào bài cũ và mở rộng khoảng ngày học. Từ và cấu trúc gắn vào buổi qua cột {@code lesson_id} của
 * chúng.
 */
@Entity
@Table(name = "lesson")
public class Lesson {

	public static final int TITLE_MAX = 120;

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "session_number", nullable = false, updatable = false)
	private int sessionNumber;

	@Column(nullable = false, length = TITLE_MAX)
	private String title;

	@Column(name = "studied_from")
	private LocalDate studiedFrom;

	@Column(name = "studied_to")
	private LocalDate studiedTo;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private LessonStatus status;

	/** Điểm cao nhất (0–100) của các bộ luyện tập đã làm xong (V11, Q63); null ⇒ chưa làm xong bộ nào. */
	@Column(name = "practice_best_percent")
	private Integer practiceBestPercent;

	/** Lần làm xong bộ luyện tập gần nhất (V11, Q63). */
	@Column(name = "practiced_at")
	private Instant practicedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Lesson() {
	}

	public Lesson(UUID userId, int sessionNumber, String title, LocalDate studiedFrom, LocalDate studiedTo,
			Instant now) {
		this.userId = userId;
		this.sessionNumber = sessionNumber;
		this.title = title;
		this.studiedFrom = studiedFrom;
		this.studiedTo = studiedTo;
		this.status = LessonStatus.NOT_STARTED;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/**
	 * Nhập lại cùng buổi: đổi tiêu đề theo file mới và mở rộng khoảng ngày học (giữ ngày sớm nhất và muộn nhất). Ngày
	 * trống ở file mới không xóa ngày đã có.
	 */
	public void mergeImport(String title, LocalDate from, LocalDate to, Instant now) {
		this.title = title;
		if (from != null && (studiedFrom == null || from.isBefore(studiedFrom))) {
			this.studiedFrom = from;
		}
		if (to != null && (studiedTo == null || to.isAfter(studiedTo))) {
			this.studiedTo = to;
		}
		this.updatedAt = now;
	}

	public void changeStatus(LessonStatus status, Instant now) {
		this.status = status;
		this.updatedAt = now;
	}

	/** Bắt đầu học buổi (mở bộ luyện tập hoặc phiên ôn của buổi): *Chưa học* ⇒ *Đang học*. Trả {@code true} nếu đổi. */
	public boolean start(Instant now) {
		if (status != LessonStatus.NOT_STARTED) {
			return false;
		}
		changeStatus(LessonStatus.IN_PROGRESS, now);
		return true;
	}

	/**
	 * Ghi kết quả một bộ luyện tập đã làm xong (Q63): giữ điểm cao nhất, cập nhật lần luyện tập gần nhất; {@code passed}
	 * thì buổi thành *Đã học*. Trả {@code true} nếu trạng thái đổi.
	 */
	public boolean recordPractice(int percent, boolean passed, Instant now) {
		this.practiceBestPercent = practiceBestPercent == null ? percent : Math.max(practiceBestPercent, percent);
		this.practicedAt = now;
		this.updatedAt = now;
		if (passed && status != LessonStatus.DONE) {
			this.status = LessonStatus.DONE;
			return true;
		}
		return false;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public int getSessionNumber() {
		return sessionNumber;
	}

	public String getTitle() {
		return title;
	}

	public LocalDate getStudiedFrom() {
		return studiedFrom;
	}

	public LocalDate getStudiedTo() {
		return studiedTo;
	}

	public LessonStatus getStatus() {
		return status;
	}

	public Integer getPracticeBestPercent() {
		return practiceBestPercent;
	}

	public Instant getPracticedAt() {
		return practicedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
