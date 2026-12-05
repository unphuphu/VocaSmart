package com.vocasmart.dashboard.dto;

import java.util.UUID;

/** Một danh mục trên Tổng quan: tên, số từ cần ôn hôm nay, tổng số từ. */
public record DashboardCategory(UUID id, String name, long dueCount, long wordCount) {
}
