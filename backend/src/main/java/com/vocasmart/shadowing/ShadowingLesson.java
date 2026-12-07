package com.vocasmart.shadowing;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Một bài Shadowing (kiến trúc mục 4.4). Dữ liệu chung cho mọi người dùng, chỉ seed bằng migration (Q33) nên
 * ứng dụng chỉ đọc.
 */
@Entity
@Table(name = "shadowing_lesson")
public class ShadowingLesson {

	@Id
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ShadowingTopic topic;

	@Column(nullable = false, length = 120)
	private String title;

	/** Giọng mẫu, hiện luôn {@code en-US} (Q50). */
	@Column(nullable = false, length = 10)
	private String accent;

	/** Thứ tự bài trong chủ đề; unique theo {@code (topic, sort_order)}. */
	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	protected ShadowingLesson() {
	}

	public UUID getId() {
		return id;
	}

	public ShadowingTopic getTopic() {
		return topic;
	}

	public String getTitle() {
		return title;
	}

	public String getAccent() {
		return accent;
	}

	public int getSortOrder() {
		return sortOrder;
	}

}
