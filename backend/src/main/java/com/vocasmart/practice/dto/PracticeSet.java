package com.vocasmart.practice.dto;

import java.util.List;
import java.util.UUID;

import com.vocasmart.domain.practice.PracticeGenerator;

/**
 * Bộ câu luyện tập của một buổi. Không có đáp án: client gửi {@code seed}, {@code count}, {@code index} và lựa chọn tới
 * {@code POST /lessons/{session}/practice/check} để server chấm.
 */
public record PracticeSet(int session, int seed, int count, int wordCount, List<Question> questions) {

	/** {@code prompt}: từ (MEANING, LISTEN), nghĩa (TERM) hoặc câu có chỗ trống {@code ___} (CLOZE). */
	public record Question(int index, PracticeGenerator.Type type, UUID wordId, String prompt, List<String> options) {
	}

}
