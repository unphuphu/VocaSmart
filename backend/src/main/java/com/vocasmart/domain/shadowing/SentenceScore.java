package com.vocasmart.domain.shadowing;

/**
 * Điểm một câu Shadowing do frontend chấm (kiến trúc mục 9.5), mỗi điểm 0–100.
 *
 * @param pronunciation điểm Phát âm
 * @param speed điểm Tốc độ
 * @param total điểm Tổng của câu
 */
public record SentenceScore(int pronunciation, int speed, int total) {

	public SentenceScore {
		requireScore(pronunciation, "pronunciation");
		requireScore(speed, "speed");
		requireScore(total, "total");
	}

	private static void requireScore(int score, String name) {
		if (score < 0 || score > 100) {
			throw new IllegalArgumentException(name + " phải trong khoảng 0–100: " + score);
		}
	}

}
