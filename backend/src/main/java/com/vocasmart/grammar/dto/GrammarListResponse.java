package com.vocasmart.grammar.dto;

import java.util.List;

/**
 * Danh sách một tab của màn Ngữ pháp, kèm số mục của cả hai tab (PRD 4.5: "Các thì tiếng Anh (12)", "Các cấu trúc
 * ngữ pháp (N)").
 */
public record GrammarListResponse(List<GrammarTopicResponse> items, GrammarTabCounts counts) {

	public record GrammarTabCounts(long tenses, long structures) {
	}

}
