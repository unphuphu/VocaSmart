package com.vocasmart.grammar;

/** Một cấu trúc ngữ pháp đã qua {@code ImportValidator}, chờ ghi thành cấu trúc cá nhân (PRD 4.11). */
public record ImportedRule(String title, String formula, String description, String example, String details) {
}
