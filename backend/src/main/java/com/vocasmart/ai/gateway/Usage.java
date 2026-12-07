package com.vocasmart.ai.gateway;

/** Token đã dùng của một lần gọi, để tính chi phí theo {@code pricing} (Task 46). */
public record Usage(long inputTokens, long outputTokens) {
}
