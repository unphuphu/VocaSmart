package com.vocasmart.domain.grammar;

/**
 * Tách ví dụ dạng "câu tiếng Anh, xuống dòng, (nghĩa tiếng Việt)" để hiển thị (PRD 4.5, kiến trúc mục 7.4). Hàm
 * thuần, chỉ dùng JDK.
 *
 * <ul>
 * <li>{@code exampleEn} là dòng không trống đầu tiên, đã cắt khoảng trắng hai đầu.</li>
 * <li>{@code exampleVi} là phần trong ngoặc đơn ở các dòng sau (nhiều dòng thì ghép bằng dấu cách). Phần đó phải
 * mở đầu bằng "(" và kết thúc bằng ")" khớp với nó; bên trong được phép có ngoặc lồng nhau.</li>
 * <li>Không tách được (chỉ có một dòng, dòng sau không nằm trong ngoặc, ngoặc rỗng) ⇒ {@code exampleVi = null}.</li>
 * </ul>
 */
public final class GrammarExampleParser {

	private GrammarExampleParser() {
	}

	public static ParsedExample parse(String example) {
		String text = example == null ? "" : example.strip();
		String[] lines = text.split("\\R", 2);
		String exampleEn = lines[0].strip();
		if (lines.length < 2) {
			return new ParsedExample(exampleEn, null);
		}
		return new ParsedExample(exampleEn, parenthesized(TextUtil.collapse(lines[1])));
	}

	/** Nội dung trong cặp ngoặc bao trọn {@code s}; {@code null} nếu {@code s} không được bao trọn hoặc rỗng. */
	private static String parenthesized(String s) {
		if (s.length() < 2 || s.charAt(0) != '(' || s.charAt(s.length() - 1) != ')') {
			return null;
		}
		if (TextUtil.matchingOpen(s, s.length() - 1) != 0) {
			return null;
		}
		String inner = TextUtil.collapse(s.substring(1, s.length() - 1));
		return inner.isEmpty() ? null : inner;
	}

}
