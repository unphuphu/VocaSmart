package com.vocasmart.chat.dto;

import java.util.List;

/** Một trang hội thoại, mới cập nhật trước; {@code page} đếm từ 0. */
public record ConversationPage(List<ConversationSummary> items, int page, int size, long totalItems, int totalPages) {

}
