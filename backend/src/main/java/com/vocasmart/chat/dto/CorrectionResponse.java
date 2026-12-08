package com.vocasmart.chat.dto;

/**
 * Lời sửa câu của người học (Q57): {@code corrected} là câu tiếng Anh đã sửa, {@code explanation} giải thích ngắn
 * bằng tiếng Việt. Chỉ hiển thị dạng văn bản thuần.
 */
public record CorrectionResponse(String corrected, String explanation) {

}
