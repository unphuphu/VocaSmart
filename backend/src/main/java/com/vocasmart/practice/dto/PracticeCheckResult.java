package com.vocasmart.practice.dto;

/**
 * Kết quả một câu. {@code answer}: chỉ số phương án đúng (dạng trắc nghiệm) hoặc {@code null}; {@code answerText}: đáp
 * án đúng dạng chữ (từ, câu đã xếp, phương án đúng). Phần còn lại để người học xem lại: từ gốc ({@code term},
 * {@code meaning}, {@code example}, {@code exampleMeaning}; {@code meaning} của câu xếp là nghĩa câu) và lời giải của
 * bài soạn sẵn ({@code explanation}); trường không áp dụng là {@code null}.
 */
public record PracticeCheckResult(int index, boolean correct, Integer answer, String answerText, String term,
		String meaning, String example, String exampleMeaning, String explanation) {
}
