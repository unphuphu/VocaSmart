package com.vocasmart.shadowing;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Một câu trong bài Shadowing (kiến trúc mục 4.4, 9.5). Dữ liệu chung, chỉ đọc. */
@Entity
@Table(name = "shadowing_sentence")
public class ShadowingSentence {

	@Id
	private UUID id;

	@Column(name = "lesson_id", nullable = false)
	private UUID lessonId;

	/** Thứ tự câu trong bài, bắt đầu từ 1. */
	@Column(nullable = false)
	private int position;

	@Column(name = "text_en", nullable = false, length = 300)
	private String textEn;

	@Column(name = "text_vi", nullable = false, length = 300)
	private String textVi;

	/** Độ dài câu ở tốc độ 1.0x, đo từ file âm thanh mẫu. */
	@Column(name = "duration_ms", nullable = false)
	private int durationMs;

	/** Đường dẫn mp3 tạo sẵn (Q50); {@code null} ⇒ màn hình dùng giọng trình duyệt. */
	@Column(name = "audio_url", length = 200)
	private String audioUrl;

	protected ShadowingSentence() {
	}

	public UUID getId() {
		return id;
	}

	public UUID getLessonId() {
		return lessonId;
	}

	public int getPosition() {
		return position;
	}

	public String getTextEn() {
		return textEn;
	}

	public String getTextVi() {
		return textVi;
	}

	public int getDurationMs() {
		return durationMs;
	}

	public String getAudioUrl() {
		return audioUrl;
	}

}
