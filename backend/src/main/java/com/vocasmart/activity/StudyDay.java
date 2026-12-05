package com.vocasmart.activity;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Một ngày có học của người dùng (kiến trúc mục 7.5). Ghi bằng upsert trong {@link StudyDayRepository}. */
@Entity
@Table(name = "study_day")
@IdClass(StudyDay.Key.class)
public class StudyDay {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@Id
	private LocalDate day;

	@Column(name = "words_reviewed", nullable = false)
	private int wordsReviewed;

	@Column(name = "words_added", nullable = false)
	private int wordsAdded;

	protected StudyDay() {
	}

	public UUID getUserId() {
		return userId;
	}

	public LocalDate getDay() {
		return day;
	}

	public int getWordsReviewed() {
		return wordsReviewed;
	}

	public int getWordsAdded() {
		return wordsAdded;
	}

	/** Khóa chính {@code (user_id, day)}. */
	public static class Key implements Serializable {

		private UUID userId;

		private LocalDate day;

		protected Key() {
		}

		public Key(UUID userId, LocalDate day) {
			this.userId = userId;
			this.day = day;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && Objects.equals(userId, key.userId) && Objects.equals(day, key.day);
		}

		@Override
		public int hashCode() {
			return Objects.hash(userId, day);
		}

	}

}
