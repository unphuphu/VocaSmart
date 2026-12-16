package com.vocasmart.vocabulary;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

interface CategoryRepository extends UserOwnedRepository<Category, UUID> {

	long countByUserId(UUID userId);

	Optional<Category> findByUserIdAndNameIgnoreCase(UUID userId, String name);

	List<Category> findByUserIdAndIdIn(UUID userId, Collection<UUID> ids);

	boolean existsByUserIdAndNameIgnoreCase(UUID userId, String name);

	boolean existsByUserIdAndNameIgnoreCaseAndIdNot(UUID userId, String name, UUID id);

	/**
	 * Số liệu của mọi danh mục trong một truy vấn ({@code COUNT ... FILTER}, không N+1). {@code categoryId} null ⇒ mọi
	 * danh mục; có giá trị ⇒ chỉ danh mục đó (vẫn lọc theo {@code userId}).
	 */
	@Query(nativeQuery = true, value = """
			select c.id as id, c.name as name, c.description as description,
			       count(w.id) as wordCount,
			       count(w.id) filter (where w.next_review_at < :startOfTomorrow) as dueCount,
			       count(w.id) filter (where w.box >= 3) as masteredCount,
			       count(w.id) filter (where w.last_reviewed_at >= :startOfToday) as reviewedTodayCount
			from category c
			left join word w on w.category_id = c.id and w.user_id = c.user_id
			where c.user_id = :userId and (cast(:categoryId as uuid) is null or c.id = cast(:categoryId as uuid))
			group by c.id
			order by c.created_at desc, lower(c.name)
			""")
	List<CategoryStats> findStats(@Param("userId") UUID userId, @Param("categoryId") UUID categoryId,
			@Param("startOfToday") Instant startOfToday, @Param("startOfTomorrow") Instant startOfTomorrow);

	@Query(nativeQuery = true, value = "select count(*) from word where category_id = :categoryId and user_id = :userId")
	long countWords(@Param("categoryId") UUID categoryId, @Param("userId") UUID userId);

}
