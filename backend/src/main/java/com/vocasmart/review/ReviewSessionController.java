package com.vocasmart.review;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.review.dto.AnswerRequest;
import com.vocasmart.review.dto.AnswerResult;
import com.vocasmart.review.dto.CreateSessionRequest;
import com.vocasmart.review.dto.ReviewSessionView;
import com.vocasmart.review.dto.ScopeOption;
import com.vocasmart.review.dto.SessionSummary;

/** API phiên ôn tập (kiến trúc mục 5.2, 5.4; mô tả ở docs/API_DESCRIPTION.md). */
@RestController
@RequestMapping("/api/v1/review-sessions")
class ReviewSessionController {

	private final ReviewSessionService reviews;

	private final ReviewAnswerService answers;

	ReviewSessionController(ReviewSessionService reviews, ReviewAnswerService answers) {
		this.reviews = reviews;
		this.answers = answers;
	}

	@GetMapping("/scopes")
	List<ScopeOption> scopes(@CurrentUser UUID userId, @RequestParam ReviewMode mode) {
		return reviews.scopes(userId, mode);
	}

	@PostMapping
	ReviewSessionView create(@CurrentUser UUID userId, @Valid @RequestBody CreateSessionRequest request) {
		return reviews.create(userId, request);
	}

	@GetMapping("/active")
	ResponseEntity<ReviewSessionView> active(@CurrentUser UUID userId) {
		return reviews.active(userId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	@GetMapping("/{id}")
	ReviewSessionView get(@CurrentUser UUID userId, @PathVariable UUID id) {
		return reviews.get(userId, id);
	}

	@PostMapping("/{id}/answers")
	AnswerResult answer(@CurrentUser UUID userId, @PathVariable UUID id, @Valid @RequestBody AnswerRequest request) {
		return answers.answer(userId, id, request);
	}

	@GetMapping("/{id}/summary")
	SessionSummary summary(@CurrentUser UUID userId, @PathVariable UUID id) {
		return answers.summary(userId, id);
	}

	@PostMapping("/{id}/retry-wrong")
	ReviewSessionView retryWrong(@CurrentUser UUID userId, @PathVariable UUID id) {
		return answers.retryWrong(userId, id);
	}

}
