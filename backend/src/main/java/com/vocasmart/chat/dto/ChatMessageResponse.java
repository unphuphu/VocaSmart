package com.vocasmart.chat.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.vocasmart.chat.ChatRole;

/**
 * Một tin nhắn; {@code suggestions} rỗng với tin USER và với tin ASSISTANT không có gợi ý. {@code correction} là lời
 * sửa câu của tin USER, {@code null} khi câu không có lỗi và với tin ASSISTANT (Q57).
 */
public record ChatMessageResponse(UUID id, ChatRole role, String content, List<SuggestionResponse> suggestions,
		CorrectionResponse correction, Instant createdAt) {

}
