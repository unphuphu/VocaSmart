package com.vocasmart.dashboard.dto;

import java.util.UUID;

/**
 * Thẻ Ngữ pháp trên Tổng quan (kiến trúc mục 7.6, PRD 4.5): "{tenseCount} thì cơ bản & {structureCount} cấu trúc của
 * bạn"; "Đang học: {currentTense} · {learnedTenses}/{tenseCount} thì". Cấu trúc cá nhân không tính vào mẫu số.
 *
 * @param currentTense thì {@code REVIEWING} cập nhật gần nhất, nếu không có thì thì {@code NOT_STARTED} đầu tiên;
 * mọi thì đều {@code LEARNED} ⇒ {@code null}
 */
public record GrammarSummary(long tenseCount, long structureCount, long learnedTenses, CurrentTense currentTense) {

	public record CurrentTense(UUID id, String titleVi, String titleEn) {
	}

}
