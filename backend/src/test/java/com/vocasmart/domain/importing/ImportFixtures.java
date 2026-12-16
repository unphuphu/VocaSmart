package com.vocasmart.domain.importing;

import java.util.List;

/** Dữ liệu dùng chung cho test nhập bài học. */
final class ImportFixtures {

	/** 12 thì hệ thống như V2. */
	static final List<ExistingContent.Tense> TENSES = List.of(
			new ExistingContent.Tense("Hiện tại đơn", "Present Simple"),
			new ExistingContent.Tense("Hiện tại tiếp diễn", "Present Continuous"),
			new ExistingContent.Tense("Hiện tại hoàn thành", "Present Perfect"),
			new ExistingContent.Tense("Hiện tại hoàn thành tiếp diễn", "Present Perfect Continuous"),
			new ExistingContent.Tense("Quá khứ đơn", "Past Simple"),
			new ExistingContent.Tense("Quá khứ tiếp diễn", "Past Continuous"),
			new ExistingContent.Tense("Quá khứ hoàn thành", "Past Perfect"),
			new ExistingContent.Tense("Quá khứ hoàn thành tiếp diễn", "Past Perfect Continuous"),
			new ExistingContent.Tense("Tương lai đơn", "Future Simple"),
			new ExistingContent.Tense("Tương lai tiếp diễn", "Future Continuous"),
			new ExistingContent.Tense("Tương lai hoàn thành", "Future Perfect"),
			new ExistingContent.Tense("Tương lai hoàn thành tiếp diễn", "Future Perfect Continuous"));

	static final ExistingContent NOTHING = ExistingContent.empty(TENSES);

	private ImportFixtures() {
	}

	static RawImport.Word word(String term, String pos, String meaning) {
		return new RawImport.Word(term, pos, meaning, "Example.", "Ví dụ.");
	}

	static RawImport.Grammar rule(String title) {
		return new RawImport.Grammar(title, "S + V", "Mô tả", "She made me rewrite it.\n(Cô ấy bắt tôi viết lại.)",
				"## Ví dụ\n> She made me rewrite it.\n= Cô ấy bắt tôi viết lại.");
	}

	static RawImport.File file(List<RawImport.Topic> topics, List<String> tenses, List<RawImport.Grammar> grammar) {
		return new RawImport.File("vocasmart-import", 1, "mistral", 20, null, "2026-11-26", "2026-11-27", topics,
				null, null, tenses, grammar);
	}

	static RawImport.Topic topic(String name, RawImport.Word... words) {
		return new RawImport.Topic(name, null, List.of(words));
	}

}
