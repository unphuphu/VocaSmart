package com.vocasmart.chat;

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

import com.vocasmart.chat.dto.ConversationDetail;
import com.vocasmart.chat.dto.ConversationPage;
import com.vocasmart.chat.dto.CreateConversationRequest;
import com.vocasmart.chat.dto.SuggestedTopicsResponse;
import com.vocasmart.common.config.Feature;
import com.vocasmart.common.config.RequiresFeature;
import com.vocasmart.common.security.CurrentUser;

/**
 * API Chat AI (kiến trúc mục 5.2; mô tả ở docs/API_DESCRIPTION.md). Tắt {@code vocasmart.features.chat} ⇒ mọi
 * endpoint trả 404. Gửi tin (SSE) là Task 50.
 */
@RestController
@RequestMapping("/api/v1")
@RequiresFeature(Feature.CHAT)
class ChatController {

	private final ConversationService conversations;

	ChatController(ConversationService conversations) {
		this.conversations = conversations;
	}

	@GetMapping("/chat/suggested-topics")
	SuggestedTopicsResponse suggestedTopics() {
		return conversations.suggestedTopics();
	}

	@GetMapping("/conversations")
	ConversationPage list(@CurrentUser UUID userId, @RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		return conversations.list(userId, page, size);
	}

	@GetMapping("/conversations/{id}")
	ConversationDetail get(@CurrentUser UUID userId, @PathVariable UUID id) {
		return conversations.get(userId, id);
	}

	@PostMapping("/conversations")
	@ResponseStatus(HttpStatus.CREATED)
	ConversationDetail create(@CurrentUser UUID userId, @Valid @RequestBody CreateConversationRequest request) {
		return conversations.open(userId, request.topicInput());
	}

	@DeleteMapping("/conversations/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUser UUID userId, @PathVariable UUID id) {
		conversations.delete(userId, id);
	}

}
