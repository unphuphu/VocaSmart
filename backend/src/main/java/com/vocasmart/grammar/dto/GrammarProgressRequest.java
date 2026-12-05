package com.vocasmart.grammar.dto;

import jakarta.validation.constraints.NotNull;

import com.vocasmart.grammar.GrammarStatus;

/** Đổi trạng thái học của người gọi với một thì/cấu trúc (PRD 4.5). */
public record GrammarProgressRequest(@NotNull GrammarStatus status) {
}
