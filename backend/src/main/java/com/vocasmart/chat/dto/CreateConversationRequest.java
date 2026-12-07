package com.vocasmart.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Chủ đề người dùng nhập hoặc chọn (PRD 4.6): 1–100 ký tự, không toàn khoảng trắng. */
public record CreateConversationRequest(@NotBlank @Size(max = 100) String topicInput) {

}
