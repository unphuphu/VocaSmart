package com.vocasmart.shadowing;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.config.Feature;
import com.vocasmart.common.config.RequiresFeature;
import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.shadowing.dto.ShadowingAttemptRequest;
import com.vocasmart.shadowing.dto.ShadowingAttemptResponse;
import com.vocasmart.shadowing.dto.ShadowingLessonListResponse;
import com.vocasmart.shadowing.dto.ShadowingLessonResponse;

/**
 * API Shadowing (kiến trúc mục 5.3; mô tả ở docs/API_DESCRIPTION.md). Tắt {@code vocasmart.features.shadowing} ⇒ mọi
 * endpoint trả 404.
 */
@RestController
@RequestMapping("/api/v1/shadowing/lessons")
@RequiresFeature(Feature.SHADOWING)
class ShadowingController {

	private final ShadowingService shadowing;

	ShadowingController(ShadowingService shadowing) {
		this.shadowing = shadowing;
	}

	@GetMapping
	ShadowingLessonListResponse list(@CurrentUser UUID userId,
			@RequestParam(required = false) ShadowingTopic topic) {
		return shadowing.list(userId, topic);
	}

	@GetMapping("/{id}")
	ShadowingLessonResponse get(@CurrentUser UUID userId, @PathVariable UUID id) {
		return shadowing.get(userId, id);
	}

	@PostMapping("/{id}/attempts")
	@ResponseStatus(HttpStatus.CREATED)
	ShadowingAttemptResponse submit(@CurrentUser UUID userId, @PathVariable UUID id,
			@Valid @RequestBody ShadowingAttemptRequest request) {
		return shadowing.submit(userId, id, request);
	}

}
