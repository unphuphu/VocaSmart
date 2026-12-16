package com.vocasmart.domain.importing;

/**
 * Mã thông báo khi kiểm tra file nhập (spec Nhập bài học, bảng *Chuẩn hóa và cảnh báo*). Frontend đổi mã thành câu tiếng
 * Việt trong {@code messages.ts}; backend không trả câu chữ.
 */
public enum ImportIssueCode {

	// ---- Lỗi cả file: không nhập được gì.
	NOT_JSON(Severity.FILE_ERROR),
	FORMAT_INVALID(Severity.FILE_ERROR),
	VERSION_UNSUPPORTED(Severity.FILE_ERROR),
	SESSION_REQUIRED(Severity.FILE_ERROR),
	SESSION_OUT_OF_RANGE(Severity.FILE_ERROR),
	EMPTY_FILE(Severity.FILE_ERROR),
	TOO_MANY_TOPICS(Severity.FILE_ERROR),
	TOO_MANY_WORDS(Severity.FILE_ERROR),
	TOO_MANY_GRAMMAR(Severity.FILE_ERROR),

	// ---- Cảnh báo cả file: vẫn nhập được.
	LEGACY_FORMAT(Severity.WARNING),
	DATE_INVALID(Severity.WARNING),
	DATE_RANGE_INVALID(Severity.WARNING),
	SOURCE_TRUNCATED(Severity.WARNING),
	TENSE_UNKNOWN(Severity.WARNING),

	// ---- Chủ đề.
	TOPIC_NAME_REQUIRED(Severity.ERROR),
	TOPIC_NAME_TOO_LONG(Severity.ERROR),
	TOPIC_DESCRIPTION_TOO_LONG(Severity.WARNING),

	// ---- Từng dòng: lỗi (không nhập dòng đó).
	REQUIRED(Severity.ERROR),
	TOO_LONG(Severity.ERROR),
	TOPIC_INVALID(Severity.ERROR),

	// ---- Từng dòng: trùng (bỏ qua, hoặc cập nhật nếu người học chọn).
	DUPLICATE_IN_FILE(Severity.DUPLICATE),
	DUPLICATE_EXISTING(Severity.DUPLICATE),
	DUPLICATE_SYSTEM_TENSE(Severity.DUPLICATE),

	// ---- Từng dòng: cảnh báo (vẫn nhập).
	MEANING_HAS_PARENTHESES(Severity.WARNING),
	MEANING_PARENTHESES_REMOVED(Severity.WARNING),
	PART_OF_SPEECH_UNKNOWN(Severity.WARNING),
	TITLE_MISSING_ENGLISH(Severity.WARNING),
	DETAILS_NO_EXAMPLES(Severity.WARNING),
	DETAILS_EXAMPLE_WITHOUT_MEANING(Severity.WARNING);

	public enum Severity {

		FILE_ERROR, ERROR, DUPLICATE, WARNING

	}

	private final Severity severity;

	ImportIssueCode(Severity severity) {
		this.severity = severity;
	}

	public Severity severity() {
		return severity;
	}

}
