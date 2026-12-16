package com.vocasmart.importing;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.importing.dto.ImportBatchResponse;
import com.vocasmart.importing.dto.ImportPreviewResponse;
import com.vocasmart.importing.dto.ImportRequest;
import com.vocasmart.importing.dto.ImportResultResponse;
import com.vocasmart.importing.dto.UndoImportResponse;

/** API nhập bài học (kiến trúc mục 5.3a; mô tả ở docs/API_DESCRIPTION.md mục Nhập bài học). */
@RestController
@RequestMapping("/api/v1/imports")
class ImportController {

	private final ImportService imports;

	ImportController(ImportService imports) {
		this.imports = imports;
	}

	@PostMapping("/preview")
	ImportPreviewResponse preview(@CurrentUser UUID userId, @Valid @RequestBody ImportRequest request) {
		return imports.preview(userId, request);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ImportResultResponse commit(@CurrentUser UUID userId, @Valid @RequestBody ImportRequest request) {
		return imports.commit(userId, request);
	}

	@GetMapping
	ImportBatchResponse.Page history(@CurrentUser UUID userId, @RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
		return imports.history(userId, page, size);
	}

	@DeleteMapping("/{id}")
	UndoImportResponse undo(@CurrentUser UUID userId, @PathVariable UUID id) {
		return imports.undo(userId, id);
	}

}
