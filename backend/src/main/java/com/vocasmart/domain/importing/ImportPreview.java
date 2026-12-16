package com.vocasmart.domain.importing;

import java.time.LocalDate;
import java.util.List;

/**
 * Kết quả kiểm tra một file (kiến trúc mục 7.8): giá trị đã chuẩn hóa và trạng thái từng dòng. Khi
 * {@link #fileValid()} là {@code false} thì không nhập được gì; lý do nằm ở {@link #fileIssues()}.
 */
public record ImportPreview(boolean fileValid, List<ImportIssue> fileIssues, Integer session, LocalDate studiedFrom,
		LocalDate studiedTo, String source, List<TopicPreview> topics, List<GrammarPreview> grammar,
		List<String> tenses) {

	public record TopicPreview(String name, String description, List<ImportIssue> issues, List<WordPreview> words) {
	}

	/**
	 * Một từ. {@code partOfSpeech} là tên hằng của {@code PartOfSpeech} ({@code NOUN}, {@code PHRASAL_VERB}…) hoặc
	 * {@code null}.
	 */
	public record WordPreview(int index, RowStatus status, List<ImportIssue> issues, String term, String partOfSpeech,
			String meaning, String example, String exampleMeaning) {
	}

	/**
	 * Một cấu trúc. {@code details} giữ nguyên văn như trong file. {@code matchedTense} là tên tiếng Anh của thì hệ
	 * thống khi tiêu đề trùng một thì (dòng đó là *Trùng* và thì được thêm vào {@link ImportPreview#tenses()}).
	 */
	public record GrammarPreview(int index, RowStatus status, List<ImportIssue> issues, String title, String formula,
			String description, String example, String details, String matchedTense) {
	}

	public static ImportPreview invalid(List<ImportIssue> issues) {
		return new ImportPreview(false, List.copyOf(issues), null, null, null, null, List.of(), List.of(), List.of());
	}

	/** Số dòng sẽ được ghi khi nhập (Mới hoặc Cảnh báo). */
	public int importableCount() {
		long words = topics.stream()
			.flatMap(t -> t.words().stream())
			.filter(w -> w.status() == RowStatus.NEW || w.status() == RowStatus.WARNING)
			.count();
		long rules = grammar.stream()
			.filter(g -> g.status() == RowStatus.NEW || g.status() == RowStatus.WARNING)
			.count();
		return (int) (words + rules);
	}

}
