package com.vocasmart.domain.importing;

import java.util.List;

/**
 * Nội dung file {@code vocasmart-import} v1 đúng như trong JSON, chưa kiểm tra (kiến trúc mục 7.8). Service parse JSON
 * thành các record này (trường thiếu là {@code null}); domain không phụ thuộc thư viện JSON.
 * <p>
 * {@code day}, {@code category}, {@code words} là dạng thử đầu tiên với Mistral (một chủ đề duy nhất ở cấp ngoài), vẫn
 * được đọc để không phải xuất lại các file cũ.
 */
public final class RawImport {

	private RawImport() {
	}

	public record File(String format, Integer version, String source, Integer session, Integer day, String studiedFrom,
			String studiedTo, List<Topic> topics, Topic category, List<Word> words, List<String> tenses,
			List<Grammar> grammar) {
	}

	/** Một chủ đề từ vựng; ở dạng cũ, {@code category} chỉ có {@code name} và {@code description}. */
	public record Topic(String name, String description, List<Word> words) {
	}

	public record Word(String term, String partOfSpeech, String meaning, String example, String exampleMeaning) {
	}

	public record Grammar(String title, String formula, String description, String example, String details) {
	}

}
