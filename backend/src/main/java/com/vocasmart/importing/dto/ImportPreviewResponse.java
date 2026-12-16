package com.vocasmart.importing.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.vocasmart.domain.importing.RowStatus;

/**
 * Kết quả {@code POST /imports/preview} (PRD 4.11). {@code fileValid = false} ⇒ không nhập được gì, lý do ở
 * {@code fileIssues}. {@code alreadyImportedAt} có giá trị khi đúng file này đã được nhập trước đó.
 */
public record ImportPreviewResponse(boolean fileValid, List<ImportIssueResponse> fileIssues, Integer session,
		LocalDate studiedFrom, LocalDate studiedTo, String source, Instant alreadyImportedAt, boolean lessonExists,
		List<Topic> topics, List<Rule> grammar, List<String> tenses, Summary summary) {

	/**
	 * Một chủ đề. {@code categoryId} là danh mục sẽ nhận các từ khi đã có (cùng tên, hoặc người dùng chọn);
	 * {@code null} ⇒ sẽ tạo danh mục mới tên {@code categoryName}.
	 */
	public record Topic(String name, String description, List<ImportIssueResponse> issues, UUID categoryId,
			String categoryName, List<Word> words) {
	}

	public record Word(int index, RowStatus status, List<ImportIssueResponse> issues, String term, String partOfSpeech,
			String meaning, String example, String exampleMeaning) {
	}

	public record Rule(int index, RowStatus status, List<ImportIssueResponse> issues, String title, String formula,
			String description, String example, String details, String matchedTense) {
	}

	/** Số dòng theo trạng thái; {@code importable} = Mới + Cảnh báo (từ và cấu trúc). */
	public record Summary(int words, int grammar, int newRows, int warningRows, int duplicateRows, int errorRows,
			int importable, int newCategories) {
	}

}
