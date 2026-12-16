package com.vocasmart.importing.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Một dòng lịch sử nhập. {@code session} null khi buổi học đã bị xóa. */
public record ImportBatchResponse(UUID id, Integer session, String source, int wordsCreated, int wordsUpdated,
		int grammarCreated, int skipped, Instant createdAt) {

	public record Page(List<ImportBatchResponse> items, int page, int size, long totalItems, int totalPages) {
	}

}
