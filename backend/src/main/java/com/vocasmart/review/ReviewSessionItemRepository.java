package com.vocasmart.review;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Item không có cột {@code user_id}; mọi truy vấn lọc qua chủ phiên ({@code review_session.user_id}) để giữ nguyên tắc
 * cách ly dữ liệu (kiến trúc mục 6.3).
 */
interface ReviewSessionItemRepository extends Repository<ReviewSessionItem, UUID> {

	<S extends ReviewSessionItem> List<S> saveAll(Iterable<S> items);

	ReviewSessionItem saveAndFlush(ReviewSessionItem item);

	@Query("""
			select i from ReviewSessionItem i
			where i.id = :itemId and i.sessionId = :sessionId
			  and exists (select 1 from ReviewSession s where s.id = i.sessionId and s.userId = :userId)
			""")
	Optional<ReviewSessionItem> findOwned(@Param("itemId") UUID itemId, @Param("sessionId") UUID sessionId,
			@Param("userId") UUID userId);

	@Query("""
			select i from ReviewSessionItem i
			where i.sessionId = :sessionId and i.answeredAt is null
			  and exists (select 1 from ReviewSession s where s.id = i.sessionId and s.userId = :userId)
			order by i.position
			""")
	List<ReviewSessionItem> findUnanswered(@Param("sessionId") UUID sessionId, @Param("userId") UUID userId);

}
