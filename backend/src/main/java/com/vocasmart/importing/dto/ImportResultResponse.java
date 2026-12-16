package com.vocasmart.importing.dto;

import java.util.UUID;

/** Kết quả {@code POST /imports}: lần nhập vừa tạo và số mục đã ghi. */
public record ImportResultResponse(UUID importId, int session, int wordsCreated, int wordsUpdated,
		int grammarCreated, int skipped, int tensesLinked) {
}
