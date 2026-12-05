package com.vocasmart.search;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.domain.grammar.GrammarTitleParser;
import com.vocasmart.domain.grammar.ParsedTitle;
import com.vocasmart.search.dto.SearchItem;
import com.vocasmart.search.dto.SearchResponse;

/** Tìm kiếm toàn cục (PRD 4.9, kiến trúc mục 5.6): q 2–50 ký tự, tối đa 10 gợi ý. */
@Service
public class SearchService {

	private final SearchRepository repository;

	SearchService(SearchRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public SearchResponse search(UUID userId, String query) {
		String q = query.strip();
		if (q.length() < 2) {
			throw new ApiException(ErrorCode.VALIDATION_ERROR, Map.of("errors", Map.of("q", "Size")));
		}
		// Mẫu LIKE: thoát ký tự đặc biệt để người dùng gõ % hoặc _ không thành ký tự đại diện.
		String escaped = q.toLowerCase(Locale.ROOT)
			.replace("\\", "\\\\")
			.replace("%", "\\%")
			.replace("_", "\\_");
		var items = repository.search(userId, q, escaped + "%", "%" + escaped + "%")
			.stream()
			.map(SearchService::toItem)
			.toList();
		return new SearchResponse(items);
	}

	/**
	 * Cấu trúc cá nhân lưu nguyên tiêu đề "Tên tiếng Việt (Tên tiếng Anh)" trong {@code title_vi} (V1, Q46). Tách
	 * giống màn Ngữ pháp để gợi ý hiện "Second Conditional - Câu điều kiện loại 2"; không tách được thì giữ nguyên.
	 */
	private static SearchItem toItem(SearchRepository.SearchRow row) {
		SearchResultType type = SearchResultType.valueOf(row.getType());
		String title = row.getTitle();
		String subtitle = row.getSubtitle();
		if (type == SearchResultType.STRUCTURE) {
			ParsedTitle parsed = GrammarTitleParser.parse(title);
			if (parsed.titleEn() != null) {
				title = parsed.titleEn();
				subtitle = parsed.titleVi();
			}
		}
		return new SearchItem(type, row.getId(), title, subtitle, row.getCategoryId());
	}

}
