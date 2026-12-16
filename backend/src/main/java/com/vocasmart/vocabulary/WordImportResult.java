package com.vocasmart.vocabulary;

/** Kết quả ghi các từ của một chủ đề khi nhập bài học: tạo mới, cập nhật (từ đã có), bỏ qua (từ đã có, không sửa). */
public record WordImportResult(int created, int updated, int skipped) {

	public WordImportResult plus(WordImportResult other) {
		return new WordImportResult(created + other.created, updated + other.updated, skipped + other.skipped);
	}

	public static WordImportResult none() {
		return new WordImportResult(0, 0, 0);
	}

}
