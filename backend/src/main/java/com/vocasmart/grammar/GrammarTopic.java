package com.vocasmart.grammar;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Một thì hệ thống ({@code TENSE}, {@code userId = null}) hoặc cấu trúc cá nhân ({@code CUSTOM}) (kiến trúc mục 4.3).
 * <p>
 * Thì hệ thống lưu sẵn {@code title_vi} / {@code title_en} riêng (V2). Cấu trúc cá nhân lưu <b>nguyên tiêu đề người
 * dùng nhập</b> trong {@code title_vi} và {@code title_en = null}; API tách bằng {@code GrammarTitleParser} khi đọc, nên
 * màn Sửa nhận lại đúng chuỗi đã nhập.
 */
@Entity
@Table(name = "grammar_topic")
public class GrammarTopic {

	@Id
	@GeneratedValue
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10, updatable = false)
	private GrammarKind kind;

	/** Cột {@code owner_user_id}; đặt tên {@code userId} để dùng được {@code UserOwnedRepository}. */
	@Column(name = "owner_user_id", updatable = false)
	private UUID userId;

	@Column(name = "title_vi", nullable = false, length = 120)
	private String titleVi;

	@Column(name = "title_en", length = 120)
	private String titleEn;

	@Column(nullable = false, length = 200)
	private String formula;

	@Column(nullable = false, columnDefinition = "text")
	private String description;

	@Column(nullable = false, columnDefinition = "text")
	private String example;

	/** Bài học chi tiết (V3); cấu trúc cá nhân không bắt buộc (Q48). */
	@Column(columnDefinition = "text")
	private String details;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** Buổi học chứa cấu trúc (chỉ CUSTOM) này, khi được nhập từ file (V9); null nếu thêm tay hoặc buổi đã bị xóa. */
	@Column(name = "lesson_id")
	private UUID lessonId;

	/** Lần nhập đã tạo cấu trúc (chỉ CUSTOM) này (V9), dùng để hoàn tác; null nếu thêm tay. */
	@Column(name = "import_batch_id")
	private UUID importBatchId;

	protected GrammarTopic() {
	}

	/** Cấu trúc cá nhân mới. */
	static GrammarTopic custom(UUID userId, String title, String formula, String description, String example,
			String details, Instant now) {
		GrammarTopic topic = new GrammarTopic();
		topic.kind = GrammarKind.CUSTOM;
		topic.userId = userId;
		topic.createdAt = now;
		topic.update(title, formula, description, example, details, now);
		return topic;
	}

	/** Cấu trúc cá nhân tạo bởi một lần nhập bài học (V9). */
	static GrammarTopic imported(UUID userId, String title, String formula, String description, String example,
			String details, UUID lessonId, UUID importBatchId, Instant now) {
		GrammarTopic topic = custom(userId, title, formula, description, example, details, now);
		topic.lessonId = lessonId;
		topic.importBatchId = importBatchId;
		return topic;
	}

	/** Gắn cấu trúc đã có vào buổi học vừa nhập, nếu nó chưa thuộc buổi nào. */
	void attachToLesson(UUID lessonId) {
		if (this.lessonId == null) {
			this.lessonId = lessonId;
		}
	}

	public String getTitleVi() {
		return titleVi;
	}

	void update(String title, String formula, String description, String example, String details, Instant now) {
		this.titleVi = title;
		this.titleEn = null;
		this.formula = formula;
		this.description = description;
		this.example = example;
		this.details = details;
		this.updatedAt = now;
	}

	public UUID getLessonId() {
		return lessonId;
	}

	public UUID getImportBatchId() {
		return importBatchId;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public GrammarKind getKind() {
		return kind;
	}

}
