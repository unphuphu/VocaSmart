package com.vocasmart.vocabulary.dto;

import java.util.List;

/** Một trang từ trong danh mục; {@code page} đếm từ 0. */
public record WordPage(List<WordResponse> items, int page, int size, long totalItems, int totalPages) {

}
