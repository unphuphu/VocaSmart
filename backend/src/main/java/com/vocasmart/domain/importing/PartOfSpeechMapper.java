package com.vocasmart.domain.importing;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Đổi từ loại trong file thành tên hằng của {@code PartOfSpeech}. Chấp nhận tên hằng, chữ thường và ký hiệu của sổ học
 * ({@code n.}, {@code v.}, {@code adj.}, {@code adv.}, {@code phr. v.}, {@code expr.}). Từ có nhiều từ loại
 * ({@code n./v.}) lấy từ loại đầu tiên.
 */
final class PartOfSpeechMapper {

	private static final Map<String, String> CODES = Map.ofEntries(Map.entry("noun", "NOUN"), Map.entry("n", "NOUN"),
			Map.entry("verb", "VERB"), Map.entry("v", "VERB"), Map.entry("adjective", "ADJECTIVE"),
			Map.entry("adj", "ADJECTIVE"), Map.entry("adverb", "ADVERB"), Map.entry("adv", "ADVERB"),
			Map.entry("phrasal_verb", "PHRASAL_VERB"), Map.entry("phr_v", "PHRASAL_VERB"),
			Map.entry("phrv", "PHRASAL_VERB"), Map.entry("phrasal", "PHRASAL_VERB"), Map.entry("phrase", "PHRASE"),
			Map.entry("expr", "PHRASE"), Map.entry("expression", "PHRASE"), Map.entry("idiom", "PHRASE"));

	private PartOfSpeechMapper() {
	}

	/** Giá trị không nhận ra (kể cả chuỗi rỗng) ⇒ rỗng. Người gọi tự bỏ qua chuỗi rỗng trước khi cảnh báo. */
	static Optional<String> map(String raw) {
		String text = ImportValidator.collapse(raw).toLowerCase(Locale.ROOT);
		int slash = text.indexOf('/');
		if (slash > 0) {
			text = text.substring(0, slash);
		}
		String key = text.replaceAll("[^a-z_ ]", " ").strip().replaceAll("[ _]+", "_");
		return Optional.ofNullable(CODES.get(key));
	}

}
