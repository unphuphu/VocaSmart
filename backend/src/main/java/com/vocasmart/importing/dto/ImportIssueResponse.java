package com.vocasmart.importing.dto;

import com.vocasmart.domain.importing.ImportIssue;
import com.vocasmart.domain.importing.ImportIssueCode;

/** Một thông báo kiểm tra: mã (frontend đổi thành câu tiếng Việt) và trường liên quan. */
public record ImportIssueResponse(ImportIssueCode code, String field) {

	public static ImportIssueResponse of(ImportIssue issue) {
		return new ImportIssueResponse(issue.code(), issue.field());
	}

}
