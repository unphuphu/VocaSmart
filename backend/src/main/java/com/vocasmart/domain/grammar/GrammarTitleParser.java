package com.vocasmart.domain.grammar;

/**
 * Tách tiêu đề dạng "Tên tiếng Việt (Tên tiếng Anh)" (PRD 4.5, kiến trúc mục 7.4). Hàm thuần, chỉ dùng JDK.
 *
 * <ul>
 * <li>Lấy <b>cặp ngoặc cuối cùng</b>: ngoặc đóng khớp nằm sau cùng, ghép với ngoặc mở của nó (tính cả ngoặc lồng
 * nhau). Ví dụ {@code "A (B (C))"} ⇒ {@code titleEn = "B (C)"}; {@code "A (x) B (y)"} ⇒ {@code titleEn = "y"}.</li>
 * <li>Phần ngoài cặp ngoặc đó (trước và sau) là {@code titleVi}.</li>
 * <li>Không có cặp ngoặc khớp ⇒ {@code titleEn = null}, {@code titleVi} là cả tiêu đề.</li>
 * <li>Ngoặc rỗng ⇒ {@code titleEn = null} và bỏ cặp ngoặc rỗng khỏi {@code titleVi}.</li>
 * <li>Phần ngoài ngoặc rỗng (tiêu đề chỉ gồm một cặp ngoặc) ⇒ không tách: {@code titleVi} là cả tiêu đề.</li>
 * <li>Khoảng trắng thừa được gộp thành một dấu cách và cắt hai đầu.</li>
 * </ul>
 */
public final class GrammarTitleParser {

	private GrammarTitleParser() {
	}

	public static ParsedTitle parse(String title) {
		String whole = TextUtil.collapse(title);
		int open = -1;
		int close = whole.length();
		while (open < 0) {
			close = whole.lastIndexOf(')', close - 1);
			if (close < 0) {
				return new ParsedTitle(whole, null);
			}
			open = TextUtil.matchingOpen(whole, close);
		}
		String titleEn = TextUtil.collapse(whole.substring(open + 1, close));
		String titleVi = TextUtil.collapse(whole.substring(0, open) + " " + whole.substring(close + 1));
		if (titleVi.isEmpty()) {
			return new ParsedTitle(whole, null);
		}
		return new ParsedTitle(titleVi, titleEn.isEmpty() ? null : titleEn);
	}

}
