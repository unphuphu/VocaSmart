package com.vocasmart.practice.dto;

import java.util.List;
import java.util.UUID;

import com.vocasmart.domain.practice.PracticeGenerator;

/**
 * Bộ câu luyện tập của một buổi. Không có đáp án: client gửi {@code seed}, {@code count}, {@code index} và câu trả lời
 * tới {@code POST /lessons/{session}/practice/check} để server chấm. {@code wordCount}: số từ của buổi;
 * {@code exerciseCount}: số bài tập soạn sẵn của buổi.
 */
public record PracticeSet(int session, int seed, int count, int wordCount, int exerciseCount,
		List<Question> questions) {

	/**
	 * Một câu. {@code prompt} theo dạng: từ (MEANING, LISTEN, DICTATION; LISTEN và DICTATION chỉ đọc bằng giọng nói),
	 * nghĩa (TERM, SPELL), câu có chỗ trống {@code ___} (CLOZE, PART5), câu nghe (PART2, chỉ đọc bằng giọng nói), nghĩa
	 * của câu cần xếp (ORDER, có thể {@code null}). {@code options}: phương án (dạng trắc nghiệm), {@code tokens}: các
	 * mảnh câu đã xáo (ORDER), {@code hint}: chữ cái đầu và số chữ cái (SPELL, DICTATION). {@code wordId}: từ của câu
	 * (dạng theo từ), {@code null} với ORDER, PART5, PART2.
	 */
	public record Question(int index, PracticeGenerator.Type type, UUID wordId, String prompt, String hint,
			List<String> options, List<String> tokens) {
	}

}
