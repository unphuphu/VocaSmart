package com.vocasmart.domain.grading;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Chấm câu trả lời gõ nghĩa tiếng Việt (PRD 4.4, kiến trúc mục 7.1, Q15). Hàm thuần, chỉ dùng JDK.
 *
 * <p>
 * Câu trả lời {@code a} đúng với một nghĩa {@code m} khi: {@code a = m}; hoặc {@code a} chứa trọn {@code m} và phần thừa
 * không có từ phủ định; hoặc {@code m} chứa trọn {@code a}, {@code a} dài ≥ 3 ký tự và ≥ 60% độ dài {@code m}.
 */
public final class AnswerGrader {

	/** Nhận diện trên chữ thường <b>còn dấu</b>: sau khi bỏ dấu, "đừng" thành "dung", trùng với "dùng". */
	static final Set<String> NEGATIONS = Set.of("không", "chẳng", "chưa", "đừng");

	static final int MIN_PARTIAL_LENGTH = 3;

	static final int MIN_PARTIAL_PERCENT = 60;

	private AnswerGrader() {
	}

	public static boolean isCorrect(String answer, String meaningText) {
		List<String> answerTokens = VietnameseNormalizer.tokens(answer);
		if (answerTokens.isEmpty() || meaningText == null) {
			return false;
		}
		List<Boolean> negation = VietnameseNormalizer.accentedTokens(answer).stream().map(NEGATIONS::contains).toList();
		return Arrays.stream(meaningText.split(","))
			.map(VietnameseNormalizer::tokens)
			.filter(meaning -> !meaning.isEmpty())
			.anyMatch(meaning -> matches(answerTokens, negation, meaning));
	}

	private static boolean matches(List<String> answer, List<Boolean> negation, List<String> meaning) {
		if (answer.equals(meaning)) {
			return true;
		}
		if (containsWithoutExtraNegation(answer, negation, meaning)) {
			return true;
		}
		return isLongEnoughPart(answer, meaning);
	}

	/** {@code answer} chứa {@code meaning} liên tiếp, và các từ thừa hai bên không có từ phủ định. */
	private static boolean containsWithoutExtraNegation(List<String> answer, List<Boolean> negation,
			List<String> meaning) {
		for (int start = indexOf(answer, meaning, 0); start >= 0; start = indexOf(answer, meaning, start + 1)) {
			int end = start + meaning.size();
			boolean extraHasNegation = false;
			for (int i = 0; i < answer.size(); i++) {
				if ((i < start || i >= end) && negation.get(i)) {
					extraHasNegation = true;
					break;
				}
			}
			if (!extraHasNegation) {
				return true;
			}
		}
		return false;
	}

	/** {@code meaning} chứa {@code answer} liên tiếp, câu trả lời ≥ 3 ký tự và ≥ 60% độ dài đáp án. */
	private static boolean isLongEnoughPart(List<String> answer, List<String> meaning) {
		if (indexOf(meaning, answer, 0) < 0) {
			return false;
		}
		int answerLength = String.join(" ", answer).length();
		int meaningLength = String.join(" ", meaning).length();
		return answerLength >= MIN_PARTIAL_LENGTH && answerLength * 100 >= MIN_PARTIAL_PERCENT * meaningLength;
	}

	/** Vị trí đầu tiên từ {@code from} mà {@code needle} xuất hiện liên tiếp trong {@code haystack}, hoặc -1. */
	static int indexOf(List<String> haystack, List<String> needle, int from) {
		for (int i = from; i + needle.size() <= haystack.size(); i++) {
			if (haystack.subList(i, i + needle.size()).equals(needle)) {
				return i;
			}
		}
		return -1;
	}

}
