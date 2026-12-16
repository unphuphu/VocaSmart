package com.vocasmart.domain.importing;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dữ liệu đã có trong tài khoản mà validator cần để đánh dấu *Trùng*. Service nạp từ DB rồi truyền vào; khóa đều là
 * chuỗi đã chuẩn hóa bằng {@link ImportValidator#key(String)}.
 *
 * @param termsByTopic theo tên chủ đề (đã chuẩn hóa) ⇒ các từ đã có trong danh mục sẽ nhận chủ đề đó
 * @param customGrammarTitles tiêu đề các cấu trúc cá nhân đã có
 * @param tenses 12 thì hệ thống
 */
public record ExistingContent(Map<String, Set<String>> termsByTopic, Set<String> customGrammarTitles,
		List<Tense> tenses) {

	/** Một thì hệ thống: tên tiếng Việt và tiếng Anh như trong V2 (ví dụ "Hiện tại đơn", "Present Simple"). */
	public record Tense(String titleVi, String titleEn) {
	}

	public ExistingContent {
		termsByTopic = Map.copyOf(termsByTopic);
		customGrammarTitles = Set.copyOf(customGrammarTitles);
		tenses = List.copyOf(tenses);
	}

	public static ExistingContent empty(List<Tense> tenses) {
		return new ExistingContent(Map.of(), Set.of(), tenses);
	}

	boolean hasTerm(String topicKey, String termKey) {
		return termsByTopic.getOrDefault(topicKey, Set.of()).contains(termKey);
	}

}
