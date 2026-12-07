package com.vocasmart.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Tin người dùng gửi cho AI (PRD 4.6, kiến trúc mục 11): 1–500 ký tự, không toàn khoảng trắng. */
public record SendMessageRequest(@NotBlank @Size(max = 500) String content) {

}
