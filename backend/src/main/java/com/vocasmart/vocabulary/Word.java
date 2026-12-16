package com.vocasmart.vocabulary;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Một từ vựng trong danh mục, kèm trạng thái Leitner (kiến trúc mục 4.1, 7.2). */
@Entity
@Table(name = "word")
public class Word {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "category_id", nullable = false)
	private UUID categoryId;

	@Column(nullable = false, length = 80)
	private String term;

	@Enumerated(EnumType.STRING)
	@Column(name = "part_of_speech", length = 20)
	private PartOfSpeech partOfSpeech;

	@Column(name = "meaning_text", nullable = false, length = 200)
	private String meaning;

	@Column(length = 300)
	private String example;

	@Column(name = "example_meaning", length = 300)
	private String exampleMeaning;

	@Column(nullable = false)
	private short box;

	@Column(name = "next_review_at", nullable = false)
	private Instant nextReviewAt;

	@Column(name = "last_reviewed_at")
	private Instant lastReviewedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** Buổi học chứa từ này, khi được nhập từ file (V9); null nếu thêm tay hoặc buổi đã bị xóa. */
	@Column(name = "lesson_id")
	private UUID lessonId;

	/** Lần nhập đã tạo từ này (V9), dùng để hoàn tác; null nếu thêm tay. */
	@Column(name = "import_batch_id")
	private UUID importBatchId;

	protected Word() {
	}

	/** Từ mới: hộp 0, đến hạn ngay (ôn được trong hôm nay). */
	Word(UUID userId, WordContent content, Instant now) {
		this.userId = userId;
		apply(content);
		this.box = 0;
		this.nextReviewAt = now;
		this.createdAt = now;
		this.updatedAt = now;
	}

	/** Từ tạo bởi một lần nhập bài học (V9): như từ mới, kèm buổi học và lần nhập để hoàn tác. */
	static Word imported(UUID userId, WordContent content, UUID lessonId, UUID importBatchId, Instant now) {
		Word word = new Word(userId, content, now);
		word.lessonId = lessonId;
		word.importBatchId = importBatchId;
		return word;
	}

	/** Gắn từ đã có vào buổi học vừa nhập, nếu từ chưa thuộc buổi nào; không đổi lịch ôn. */
	void attachToLesson(UUID lessonId) {
		if (this.lessonId == null) {
			this.lessonId = lessonId;
		}
	}

	/** Sửa nội dung, không đổi lịch ôn (kiến trúc mục 5.2). */
	void update(WordContent content, Instant now) {
		apply(content);
		this.updatedAt = now;
	}

	private void apply(WordContent content) {
		this.categoryId = content.categoryId();
		this.term = content.term();
		this.partOfSpeech = content.partOfSpeech();
		this.meaning = content.meaning();
		this.example = content.example();
		this.exampleMeaning = content.exampleMeaning();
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

	public UUID getCategoryId() {
		return categoryId;
	}

	public String getTerm() {
		return term;
	}

	public PartOfSpeech getPartOfSpeech() {
		return partOfSpeech;
	}

	public String getMeaning() {
		return meaning;
	}

	public String getExample() {
		return example;
	}

	public String getExampleMeaning() {
		return exampleMeaning;
	}

	public int getBox() {
		return box;
	}

	public Instant getNextReviewAt() {
		return nextReviewAt;
	}

	public Instant getLastReviewedAt() {
		return lastReviewedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	/** Nội dung người dùng nhập, đã chuẩn hóa. */
	record WordContent(UUID categoryId, String term, PartOfSpeech partOfSpeech, String meaning, String example,
			String exampleMeaning) {
	}

}
