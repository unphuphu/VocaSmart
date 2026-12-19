package com.vocasmart.practice;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.practice.dto.PracticeCheckRequest;
import com.vocasmart.practice.dto.PracticeCheckResult;
import com.vocasmart.practice.dto.PracticeFinishRequest;
import com.vocasmart.practice.dto.PracticeFinishResult;
import com.vocasmart.practice.dto.PracticeRequest;
import com.vocasmart.practice.dto.PracticeSet;

/** Luyện tập theo buổi (spec {@code SPEC-lesson-practice.md}, API_DESCRIPTION mục 14). */
@RestController
@RequestMapping("/api/v1/lessons/{session}/practice")
class PracticeController {

	private final PracticeService practice;

	PracticeController(PracticeService practice) {
		this.practice = practice;
	}

	@PostMapping
	PracticeSet create(@CurrentUser UUID userId, @PathVariable @Min(1) @Max(365) int session,
			@Valid @RequestBody(required = false) PracticeRequest request) {
		int count = request == null ? PracticeRequest.DEFAULT_COUNT : request.countOrDefault();
		return practice.create(userId, session, count);
	}

	@PostMapping("/check")
	PracticeCheckResult check(@CurrentUser UUID userId, @PathVariable @Min(1) @Max(365) int session,
			@Valid @RequestBody PracticeCheckRequest request) {
		return practice.check(userId, session, request);
	}

	@PostMapping("/finish")
	PracticeFinishResult finish(@CurrentUser UUID userId, @PathVariable @Min(1) @Max(365) int session,
			@Valid @RequestBody PracticeFinishRequest request) {
		return practice.finish(userId, session, request);
	}

}
