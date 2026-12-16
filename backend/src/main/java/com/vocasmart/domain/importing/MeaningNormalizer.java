package com.vocasmart.domain.importing;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Chuẩn hóa nghĩa tiếng Việt của từ nhập vào (spec Nhập bài học): gộp khoảng trắng, bỏ phần trong ngoặc nếu được chọn,
 * bỏ nghĩa lặp. Nghĩa được {@code AnswerGrader} tách theo dấu phẩy, nên kết quả nối lại bằng {@code ", "}.
 */
final class MeaningNormalizer {

	private MeaningNormalizer() {
	}

	record Result(String meaning, boolean hadParentheses) {
	}

	static Result normalize(String raw, boolean stripParentheses) {
		String text = ImportValidator.collapse(raw);
		boolean hadParentheses = text.indexOf('(') >= 0 && text.indexOf(')') > text.indexOf('(');
		if (stripParentheses && hadParentheses) {
			text = removeParenthesized(text);
		}
		Set<String> seen = new LinkedHashSet<>();
		List<String> parts = new ArrayList<>();
		for (String part : text.split(",")) {
			String meaning = ImportValidator.collapse(part);
			if (!meaning.isEmpty() && seen.add(meaning.toLowerCase(Locale.ROOT))) {
				parts.add(meaning);
			}
		}
		return new Result(String.join(", ", parts), hadParentheses);
	}

	/** Bỏ mọi đoạn trong ngoặc (kể cả lồng nhau); ngoặc lẻ được giữ nguyên. */
	private static String removeParenthesized(String text) {
		StringBuilder out = new StringBuilder();
		int depth = 0;
		int openAt = -1;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '(') {
				if (depth == 0) {
					openAt = out.length();
				}
				depth++;
				out.append(c);
			}
			else if (c == ')' && depth > 0) {
				depth--;
				out.append(c);
				if (depth == 0) {
					out.setLength(openAt);
				}
			}
			else {
				out.append(c);
			}
		}
		return ImportValidator.collapse(out.toString());
	}

}
