package com.vocasmart.domain.importing;

/**
 * Một thông báo khi kiểm tra.
 *
 * @param code mã thông báo
 * @param field trường liên quan ({@code term}, {@code meaning}, {@code title}…) hoặc giá trị gây lỗi (tên thì không
 * khớp); {@code null} khi không cần
 */
public record ImportIssue(ImportIssueCode code, String field) {

	public static ImportIssue of(ImportIssueCode code) {
		return new ImportIssue(code, null);
	}

	public static ImportIssue of(ImportIssueCode code, String field) {
		return new ImportIssue(code, field);
	}

}
