package com.vocasmart.domain.shadowing;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Điểm bài Shadowing = trung bình các câu đã luyện (PRD 4.8, Q34, kiến trúc mục 9.5). Hàm thuần, chỉ dùng JDK.
 * <p>
 * Mỗi loại điểm (Phát âm, Tốc độ, Tổng) lấy trung bình riêng rồi làm tròn nửa lên về số nguyên (82,5 ⇒ 83). Điểm Tổng
 * của bài là trung bình điểm Tổng của các câu, không tính lại từ hai điểm kia, vì trọng số do frontend quyết định
 * ({@code scoring.ts}).
 */
public final class ShadowingScoreAverager {

	private ShadowingScoreAverager() {
	}

	/** {@code sentences} phải có ít nhất một câu. */
	public static LessonScore average(List<SentenceScore> sentences) {
		if (sentences.isEmpty()) {
			throw new IllegalArgumentException("Cần ít nhất một câu đã luyện");
		}
		return new LessonScore(roundedMean(sentences, SentenceScore::pronunciation),
				roundedMean(sentences, SentenceScore::speed), roundedMean(sentences, SentenceScore::total),
				sentences.size());
	}

	/** Trung bình làm tròn nửa lên, tính bằng số nguyên để không lệch do dấu phẩy động: ⌊(2·tổng + n) / 2n⌋. */
	private static int roundedMean(List<SentenceScore> sentences, ToIntFunction<SentenceScore> score) {
		long sum = 0;
		for (SentenceScore sentence : sentences) {
			sum += score.applyAsInt(sentence);
		}
		long n = sentences.size();
		return (int) ((2 * sum + n) / (2 * n));
	}

}
