package com.vocasmart.chat;

import java.util.List;
import java.util.UUID;

import com.vocasmart.common.persistence.UserOwnedRepository;

/** Hội thoại của người dùng (kiến trúc mục 6.3): mọi method lọc theo {@code userId}. */
public interface ConversationRepository extends UserOwnedRepository<Conversation, UUID> {

	/** Danh sách hội thoại, mới cập nhật trước (dùng index {@code (user_id, updated_at desc)}). */
	List<Conversation> findByUserIdOrderByUpdatedAtDescIdDesc(UUID userId);

	long countByUserId(UUID userId);

}
