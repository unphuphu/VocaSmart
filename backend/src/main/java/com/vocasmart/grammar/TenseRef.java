package com.vocasmart.grammar;

import java.util.UUID;

/** Một trong 12 thì hệ thống: mã cố định của V2 và tên như trong seed. */
public record TenseRef(UUID id, String titleVi, String titleEn) {
}
