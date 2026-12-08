package com.vocasmart.chat;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Tin nhắn của hội thoại. {@code chat_message} không có {@code user_id} nên không kế thừa
 * {@code UserOwnedRepository}; thay vào đó mọi truy vấn nhận {@code userId} và chỉ trả tin của hội thoại thuộc
 * người đó (hội thoại của người khác ⇒ rỗng, service trả 404).
 */
public interface ChatMessageRepository extends Repository<ChatMessage, UUID> {

	ChatMessage saveAndFlush(ChatMessage message);

	/** Toàn bộ tin của hội thoại, cũ trước. */
	@Query("""
			select m from ChatMessage m
			where m.conversationId = :conversationId
			  and exists (select 1 from Conversation c where c.id = m.conversationId and c.userId = :userId)
			order by m.createdAt asc, m.id asc
			""")
	List<ChatMessage> findByConversation(@Param("userId") UUID userId, @Param("conversationId") UUID conversationId);

	/** Tin đầu tiên của hội thoại (lời chào của AI); truyền {@code PageRequest.of(0, 1)}. */
	@Query("""
			select m from ChatMessage m
			where m.conversationId = :conversationId
			  and exists (select 1 from Conversation c where c.id = m.conversationId and c.userId = :userId)
			order by m.createdAt asc, m.id asc
			""")
	List<ChatMessage> findFirst(@Param("userId") UUID userId, @Param("conversationId") UUID conversationId,
			Pageable page);

	/** Ghi nhớ hội thoại mới nhất (Q58); truyền {@code PageRequest.of(0, 1)}. */
	@Query("""
			select m.memo from ChatMessage m
			where m.conversationId = :conversationId and m.memo is not null
			  and exists (select 1 from Conversation c where c.id = m.conversationId and c.userId = :userId)
			order by m.createdAt desc, m.id desc
			""")
	List<String> findLatestMemo(@Param("userId") UUID userId, @Param("conversationId") UUID conversationId,
			Pageable page);

	/** Các tin gần nhất (mới trước), gửi kèm cho AI (Q52); truyền {@code PageRequest.of(0, n)}. */
	@Query("""
			select m from ChatMessage m
			where m.conversationId = :conversationId
			  and exists (select 1 from Conversation c where c.id = m.conversationId and c.userId = :userId)
			order by m.createdAt desc, m.id desc
			""")
	List<ChatMessage> findLatest(@Param("userId") UUID userId, @Param("conversationId") UUID conversationId,
			Pageable page);

}
