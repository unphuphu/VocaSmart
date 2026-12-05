package com.vocasmart.grammar;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Trạng thái học của một người với một thì/cấu trúc (kiến trúc mục 4.3). Ghi bằng
 * {@link GrammarProgressRepository#upsert}; entity có để repository kế thừa được {@code UserOwnedRepository}.
 */
@Entity
@Table(name = "grammar_progress")
public class GrammarProgress {

	@EmbeddedId
	private GrammarProgressId id;

	/** Trùng cột với {@code id.userId}, chỉ đọc, để truy vấn sinh tự động lọc được theo {@code userId}. */
	@Column(name = "user_id", insertable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private GrammarStatus status;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected GrammarProgress() {
	}

	public GrammarProgressId getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public GrammarStatus getStatus() {
		return status;
	}

}
