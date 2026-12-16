package com.vocasmart.review;

/** Phạm vi chọn từ của phiên (kiến trúc mục 7.7). */
public enum ReviewScope {

	DUE_TODAY, LEARNED_TODAY, ALL, CATEGORY,

	/** Mọi từ của một buổi học (Phase 9, V9): Flashcard hoặc Gõ nghĩa. */
	LESSON

}
