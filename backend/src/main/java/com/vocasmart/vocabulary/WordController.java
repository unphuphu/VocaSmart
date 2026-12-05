package com.vocasmart.vocabulary;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.vocabulary.dto.WordPage;
import com.vocasmart.vocabulary.dto.WordRequest;
import com.vocasmart.vocabulary.dto.WordResponse;

/** API từ vựng (kiến trúc mục 5.2; mô tả ở docs/API_DESCRIPTION.md). */
@RestController
@RequestMapping("/api/v1")
class WordController {

	private final WordService words;

	WordController(WordService words) {
		this.words = words;
	}

	@GetMapping("/categories/{categoryId}/words")
	WordPage listInCategory(@CurrentUser UUID userId, @PathVariable UUID categoryId,
			@RequestParam(required = false) @Size(max = 50) String q,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
		return words.listInCategory(userId, categoryId, q, page, size);
	}

	@GetMapping("/words/recent")
	List<WordResponse> recent(@CurrentUser UUID userId,
			@RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
		return words.recent(userId, limit);
	}

	@PostMapping("/words")
	@ResponseStatus(HttpStatus.CREATED)
	WordResponse create(@CurrentUser UUID userId, @Valid @RequestBody WordRequest request) {
		return words.create(userId, request);
	}

	@GetMapping("/words/{id}")
	WordResponse get(@CurrentUser UUID userId, @PathVariable UUID id) {
		return words.get(userId, id);
	}

	@PutMapping("/words/{id}")
	WordResponse update(@CurrentUser UUID userId, @PathVariable UUID id, @Valid @RequestBody WordRequest request) {
		return words.update(userId, id, request);
	}

	@DeleteMapping("/words/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUser UUID userId, @PathVariable UUID id) {
		words.delete(userId, id);
	}

}
