package com.vocasmart.chat;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

/** Hội thoại của người dùng (kiến trúc mục 6.3): mọi method lọc theo {@code userId}. */
public interface ConversationRepository extends UserOwnedRepository<Conversation, UUID> {

	/** Danh sách hội thoại, mới cập nhật trước (dùng index {@code (user_id, updated_at desc)}). */
	List<Conversation> findByUserIdOrderByUpdatedAtDescIdDesc(UUID userId);

	/** Một trang hội thoại của người dùng; sắp xếp do {@code pageable} quyết định. */
	Page<Conversation> findByUserId(UUID userId, Pageable pageable);

	long countByUserId(UUID userId);

	/** Hội thoại của người dùng kèm khóa ghi, để hai lần gửi tin song song không vượt 100 tin (Task 50). */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Conversation c where c.id = :id and c.userId = :userId")
	Optional<Conversation> findForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);

}
