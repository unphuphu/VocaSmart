package com.vocasmart.importing;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.vocasmart.common.persistence.UserOwnedRepository;

/** Các lần nhập của người dùng (V9). */
interface ImportBatchRepository extends UserOwnedRepository<ImportBatch, UUID> {

	Page<ImportBatch> findByUserIdOrderByCreatedAtDescIdDesc(UUID userId, Pageable pageable);

	Optional<ImportBatch> findFirstByUserIdAndContentHashOrderByCreatedAtDesc(UUID userId, String contentHash);

}
