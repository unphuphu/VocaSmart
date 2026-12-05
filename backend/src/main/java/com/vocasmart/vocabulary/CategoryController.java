package com.vocasmart.vocabulary;

import java.util.List;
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
import com.vocasmart.vocabulary.dto.CategoryFilter;
import com.vocasmart.vocabulary.dto.CategoryListResponse;
import com.vocasmart.vocabulary.dto.CategoryOption;
import com.vocasmart.vocabulary.dto.CategoryRequest;
import com.vocasmart.vocabulary.dto.CategorySummary;
import com.vocasmart.vocabulary.dto.DeleteCategoryResponse;

/** API danh mục (kiến trúc mục 5.2; mô tả ở docs/API_DESCRIPTION.md). */
@RestController
@RequestMapping("/api/v1/categories")
class CategoryController {

	private final CategoryService categories;

	CategoryController(CategoryService categories) {
		this.categories = categories;
	}

	@GetMapping
	CategoryListResponse list(@CurrentUser UUID userId,
			@RequestParam(defaultValue = "ALL") CategoryFilter filter) {
		return categories.list(userId, filter);
	}

	@GetMapping("/options")
	List<CategoryOption> options(@CurrentUser UUID userId) {
		return categories.options(userId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	CategorySummary create(@CurrentUser UUID userId, @Valid @RequestBody CategoryRequest request) {
		return categories.create(userId, request);
	}

	@GetMapping("/{id}")
	CategorySummary get(@CurrentUser UUID userId, @PathVariable UUID id) {
		return categories.get(userId, id);
	}

	@PutMapping("/{id}")
	CategorySummary update(@CurrentUser UUID userId, @PathVariable UUID id,
			@Valid @RequestBody CategoryRequest request) {
		return categories.update(userId, id, request);
	}

	@DeleteMapping("/{id}")
	DeleteCategoryResponse delete(@CurrentUser UUID userId, @PathVariable UUID id) {
		return categories.delete(userId, id);
	}

}
