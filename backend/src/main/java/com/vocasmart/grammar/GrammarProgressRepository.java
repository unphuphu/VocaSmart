package com.vocasmart.grammar;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

interface GrammarProgressRepository extends UserOwnedRepository<GrammarProgress, GrammarProgressId> {

	/** Ghi trạng thái học; hai yêu cầu song song không trùng khóa nhờ {@code ON CONFLICT}. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(nativeQuery = true, value = """
			insert into grammar_progress (user_id, topic_id, status, updated_at)
			values (:userId, :topicId, :status, :now)
			on conflict (user_id, topic_id) do update set status = excluded.status, updated_at = excluded.updated_at
			""")
	void upsert(@Param("userId") UUID userId, @Param("topicId") UUID topicId, @Param("status") String status,
			@Param("now") Instant now);

}
