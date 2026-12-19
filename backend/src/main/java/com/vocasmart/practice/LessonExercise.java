package com.vocasmart.practice;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.vocasmart.domain.practice.PracticeGenerator.Skill;

/**
 * Bài tập soạn sẵn của một buổi (trường {@code exercises} của file nhập; V10, spec {@code SPEC-lesson-practice.md}).
 * Phương án lưu trong một cột, mỗi dòng một phương án.
 */
@Entity
@Table(name = "lesson_exercise")
public class LessonExercise {

	@Id
	@GeneratedValue
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "lesson_id", nullable = false, updatable = false)
	private UUID lessonId;

	@Column(name = "import_batch_id", updatable = false)
	private UUID importBatchId;

	@Column(nullable = false)
	private int position;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Skill skill;

	@Column(name = "toeic_part")
	private Integer toeicPart;

	@Column(columnDefinition = "text")
	private String question;

	@Column(name = "audio_text", columnDefinition = "text")
	private String audioText;

	@Column(nullable = false, columnDefinition = "text")
	private String options;

	@Column(nullable = false)
	private int answer;

	@Column(columnDefinition = "text")
	private String explanation;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected LessonExercise() {
	}

	LessonExercise(UUID userId, UUID lessonId, UUID importBatchId, int position, Skill skill, Integer toeicPart,
			String question, String audioText, List<String> options, int answer, String explanation, Instant now) {
		this.userId = userId;
		this.lessonId = lessonId;
		this.importBatchId = importBatchId;
		this.position = position;
		this.skill = skill;
		this.toeicPart = toeicPart;
		this.question = question;
		this.audioText = audioText;
		this.options = String.join("\n", options);
		this.answer = answer;
		this.explanation = explanation;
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

	public int getPosition() {
		return position;
	}

	public Skill getSkill() {
		return skill;
	}

	public Integer getToeicPart() {
		return toeicPart;
	}

	public String getQuestion() {
		return question;
	}

	public String getAudioText() {
		return audioText;
	}

	public List<String> getOptions() {
		return List.of(options.split("\n"));
	}

	public int getAnswer() {
		return answer;
	}

	public String getExplanation() {
		return explanation;
	}

}
