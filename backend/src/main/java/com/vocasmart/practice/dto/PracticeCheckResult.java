package com.vocasmart.practice.dto;

/** Kết quả một câu: đúng hay sai, phương án đúng, và từ gốc để người học xem lại. */
public record PracticeCheckResult(int index, boolean correct, int answer, String term, String meaning, String example,
		String exampleMeaning) {
}
