package com.vocasmart.importing.dto;

/** Kết quả hoàn tác một lần nhập. {@code lessonDeleted} khi buổi học không còn mục nào và đã bị xóa theo. */
public record UndoImportResponse(int deletedWords, int deletedGrammar, boolean lessonDeleted) {
}
