package com.vocasmart.importing.dto;

import java.util.UUID;

/**
 * Kết quả {@code POST /imports}: lần nhập vừa tạo và số mục đã ghi. {@code exercisesCreated}: số bài tập soạn sẵn
 * (trường {@code exercises} của file) đã thêm vào buổi.
 */
public record ImportResultResponse(UUID importId, int session, int wordsCreated, int wordsUpdated,
		int grammarCreated, int skipped, int tensesLinked, int exercisesCreated) {
}
