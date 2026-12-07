package com.vocasmart.shadowing.dto;

import java.util.List;
import java.util.UUID;

import com.vocasmart.shadowing.ShadowingTopic;

/**
 * Chi tiết bài Shadowing cho trình phát (kiến trúc mục 9.5).
 *
 * @param durationMs tổng độ dài các câu ở tốc độ 1.0x
 * @param sentences các câu theo {@code position}
 * @param lastAttempt lượt gần nhất của chính người gọi; {@code null} khi chưa luyện
 */
public record ShadowingLessonResponse(UUID id, ShadowingTopic topic, String title, String accent, int sentenceCount,
		long durationMs, List<ShadowingSentenceResponse> sentences, ShadowingAttemptResponse lastAttempt) {

	/**
	 * @param position thứ tự câu trong bài, bắt đầu từ 1; là khóa khi nộp điểm
	 * @param durationMs độ dài câu ở tốc độ 1.0x, đo từ file mp3
	 * @param audioUrl đường dẫn mp3 tạo sẵn (Q50); {@code null} ⇒ dùng giọng trình duyệt
	 */
	public record ShadowingSentenceResponse(int position, String textEn, String textVi, int durationMs,
			String audioUrl) {
	}

}
