package com.vocasmart.translation;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.config.Feature;
import com.vocasmart.common.config.RequiresFeature;
import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.translation.dto.TranslationRequest;
import com.vocasmart.translation.dto.TranslationResponse;

/**
 * API Dịch (kiến trúc mục 5.5, 8.5; mô tả ở docs/API_DESCRIPTION.md). Tắt {@code vocasmart.features.translation} ⇒
 * 404 trước khi đọc body.
 */
@RestController
@RequestMapping("/api/v1/translations")
@RequiresFeature(Feature.TRANSLATION)
class TranslationController {

	private final TranslationService translation;

	TranslationController(TranslationService translation) {
		this.translation = translation;
	}

	@PostMapping
	TranslationResponse translate(@CurrentUser UUID userId, @Valid @RequestBody TranslationRequest request) {
		return translation.translate(userId, request);
	}

}
