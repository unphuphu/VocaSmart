package com.vocasmart.grammar;

import java.util.UUID;

import jakarta.validation.Valid;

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
import com.vocasmart.grammar.dto.GrammarListResponse;
import com.vocasmart.grammar.dto.GrammarProgressRequest;
import com.vocasmart.grammar.dto.GrammarRequest;
import com.vocasmart.grammar.dto.GrammarTopicResponse;

/** API ngữ pháp (kiến trúc mục 5.2; mô tả ở docs/API_DESCRIPTION.md). */
@RestController
@RequestMapping("/api/v1/grammar")
class GrammarController {

	private final GrammarService grammar;

	GrammarController(GrammarService grammar) {
		this.grammar = grammar;
	}

	@GetMapping
	GrammarListResponse list(@CurrentUser UUID userId, @RequestParam(defaultValue = "TENSE") GrammarKind kind) {
		return grammar.list(userId, kind);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	GrammarTopicResponse create(@CurrentUser UUID userId, @Valid @RequestBody GrammarRequest request) {
		return grammar.create(userId, request);
	}

	@GetMapping("/{id}")
	GrammarTopicResponse get(@CurrentUser UUID userId, @PathVariable UUID id) {
		return grammar.get(userId, id);
	}

	@PutMapping("/{id}")
	GrammarTopicResponse update(@CurrentUser UUID userId, @PathVariable UUID id,
			@Valid @RequestBody GrammarRequest request) {
		return grammar.update(userId, id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUser UUID userId, @PathVariable UUID id) {
		grammar.delete(userId, id);
	}

	@PutMapping("/{id}/progress")
	GrammarTopicResponse updateProgress(@CurrentUser UUID userId, @PathVariable UUID id,
			@Valid @RequestBody GrammarProgressRequest request) {
		return grammar.updateProgress(userId, id, request.status());
	}

}
