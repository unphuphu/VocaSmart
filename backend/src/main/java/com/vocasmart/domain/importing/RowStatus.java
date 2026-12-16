package com.vocasmart.domain.importing;

import java.util.List;

/** Trạng thái một từ hoặc một cấu trúc ở bước xem trước: Mới, Trùng, Cảnh báo, Lỗi (ưu tiên từ phải sang trái). */
public enum RowStatus {

	NEW, WARNING, DUPLICATE, ERROR;

	static RowStatus of(List<ImportIssue> issues) {
		RowStatus status = NEW;
		for (ImportIssue issue : issues) {
			RowStatus s = switch (issue.code().severity()) {
				case FILE_ERROR, ERROR -> ERROR;
				case DUPLICATE -> DUPLICATE;
				case WARNING -> WARNING;
			};
			if (s.ordinal() > status.ordinal()) {
				status = s;
			}
		}
		return status;
	}

}
