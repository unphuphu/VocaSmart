package com.vocasmart.domain.grading;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Chuẩn hóa chuỗi tiếng Việt để so đáp án (kiến trúc mục 7.1): chữ thường, bỏ dấu, bỏ dấu câu, gộp khoảng trắng.
 * Hàm thuần, chỉ dùng JDK.
 */
public final class VietnameseNormalizer {

	private static final Locale VIETNAMESE = Locale.forLanguageTag("vi");

	private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

	/** Mọi ký tự không phải chữ hoặc số (kể cả chữ có dấu) được coi là dấu câu. */
	private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");

	private VietnameseNormalizer() {
	}

	/**
	 * Tách thành từ, chữ thường, <b>còn dấu</b>. Dùng để nhận diện từ phủ định trước khi bỏ dấu. Ranh giới từ trùng với
	 * {@link #tokens(String)} nên hai danh sách khớp nhau theo vị trí.
	 */
	public static List<String> accentedTokens(String text) {
		if (text == null) {
			return List.of();
		}
		String cleaned = NON_WORD.matcher(text.toLowerCase(VIETNAMESE)).replaceAll(" ").strip();
		return cleaned.isEmpty() ? List.of() : Arrays.asList(cleaned.split(" "));
	}

	/** Tách thành từ đã chuẩn hóa: chữ thường, bỏ dấu ({@code đ} → {@code d}), bỏ dấu câu. */
	public static List<String> tokens(String text) {
		return accentedTokens(text).stream().map(VietnameseNormalizer::removeAccents).toList();
	}

	/** Chuỗi đã chuẩn hóa, các từ cách nhau một khoảng trắng. */
	public static String normalize(String text) {
		return String.join(" ", tokens(text));
	}

	static String removeAccents(String token) {
		String withoutD = token.replace('đ', 'd').replace('Đ', 'D');
		return COMBINING_MARKS.matcher(Normalizer.normalize(withoutD, Normalizer.Form.NFD)).replaceAll("");
	}

}
