package com.vocasmart.domain.grammar;

import java.util.regex.Pattern;

/** Tiện ích chuỗi dùng chung cho các parser ngữ pháp. */
final class TextUtil {

	private static final Pattern WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

	private TextUtil() {
	}

	/** Gộp mọi chuỗi khoảng trắng (kể cả xuống dòng) thành một dấu cách rồi cắt hai đầu; {@code null} ⇒ "". */
	static String collapse(String s) {
		if (s == null) {
			return "";
		}
		return WHITESPACE.matcher(s).replaceAll(" ").strip();
	}

	/**
	 * Vị trí ngoặc mở khớp với ngoặc đóng ở {@code close}, đếm cả ngoặc lồng nhau; -1 nếu không có.
	 */
	static int matchingOpen(String s, int close) {
		int depth = 0;
		for (int i = close - 1; i >= 0; i--) {
			char c = s.charAt(i);
			if (c == ')') {
				depth++;
			}
			else if (c == '(') {
				if (depth == 0) {
					return i;
				}
				depth--;
			}
		}
		return -1;
	}

}
