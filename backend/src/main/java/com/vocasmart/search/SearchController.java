package com.vocasmart.search;

import java.util.UUID;

import jakarta.validation.constraints.Size;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.search.dto.SearchResponse;

/** API tìm kiếm toàn cục (kiến trúc mục 5.6; mô tả ở docs/API_DESCRIPTION.md mục 7). */
@RestController
@RequestMapping("/api/v1")
class SearchController {

	private final SearchService search;

	SearchController(SearchService search) {
		this.search = search;
	}

	@GetMapping("/search")
	SearchResponse search(@CurrentUser UUID userId, @RequestParam @Size(max = 50) String q) {
		return search.search(userId, q);
	}

}
