package com.vocasmart.review;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Truy vấn chọn từ cho phiên ôn tập (kiến trúc mục 7.7). Mọi truy vấn lọc theo {@code user_id}. Mỗi tập từ có một cặp
 * truy vấn: lấy id (có thứ tự, giới hạn) và đếm.
 */
interface ReviewWordRepository extends Repository<ReviewSession, UUID> {

	// --- Đến hạn hôm nay: next_review_at < 00:00 ngày mai theo múi giờ người dùng ---

	@Query(nativeQuery = true, value = """
			select id from word where user_id = :userId and next_review_at < :before
			order by next_review_at, id limit :limit
			""")
	List<UUID> dueOldestFirst(@Param("userId") UUID userId, @Param("before") Instant before,
			@Param("limit") int limit);

	@Query(nativeQuery = true, value = """
			select id from word where user_id = :userId and category_id = :categoryId and next_review_at < :before
			order by next_review_at, id limit :limit
			""")
	List<UUID> dueInCategoryOldestFirst(@Param("userId") UUID userId, @Param("categoryId") UUID categoryId,
			@Param("before") Instant before, @Param("limit") int limit);

	@Query(nativeQuery = true, value = """
			select id from word where user_id = :userId and next_review_at < :before order by random() limit :limit
			""")
	List<UUID> dueRandom(@Param("userId") UUID userId, @Param("before") Instant before, @Param("limit") int limit);

	@Query(nativeQuery = true, value = """
			select id from word where user_id = :userId and category_id = :categoryId and next_review_at < :before
			order by random() limit :limit
			""")
	List<UUID> dueInCategoryRandom(@Param("userId") UUID userId, @Param("categoryId") UUID categoryId,
			@Param("before") Instant before, @Param("limit") int limit);

	@Query(nativeQuery = true,
			value = "select count(*) from word where user_id = :userId and next_review_at < :before")
	long countDue(@Param("userId") UUID userId, @Param("before") Instant before);

	// --- Học hôm nay: thêm hoặc ôn trong ngày ---

	@Query(nativeQuery = true, value = """
			select id from word where user_id = :userId and (created_at >= :since or last_reviewed_at >= :since)
			order by random() limit :limit
			""")
	List<UUID> learnedSince(@Param("userId") UUID userId, @Param("since") Instant since, @Param("limit") int limit);

	@Query(nativeQuery = true, value = """
			select count(*) from word where user_id = :userId and (created_at >= :since or last_reviewed_at >= :since)
			""")
	long countLearnedSince(@Param("userId") UUID userId, @Param("since") Instant since);

	// --- Theo tuần: thêm, hoặc có câu trả lời sai, từ mốc since ---

	@Query(nativeQuery = true, value = """
			select w.id from word w
			where w.user_id = :userId
			  and (w.created_at >= :since or exists (
			        select 1 from review_session_item i join review_session s on s.id = i.session_id
			        where i.word_id = w.id and s.user_id = :userId and i.is_correct = false and i.answered_at >= :since))
			order by random() limit :limit
			""")
	List<UUID> addedOrWrongSince(@Param("userId") UUID userId, @Param("since") Instant since,
			@Param("limit") int limit);

	@Query(nativeQuery = true, value = """
			select count(*) from word w
			where w.user_id = :userId
			  and (w.created_at >= :since or exists (
			        select 1 from review_session_item i join review_session s on s.id = i.session_id
			        where i.word_id = w.id and s.user_id = :userId and i.is_correct = false and i.answered_at >= :since))
			""")
	long countAddedOrWrongSince(@Param("userId") UUID userId, @Param("since") Instant since);

	// --- Toàn bộ kho và theo danh mục ---

	@Query(nativeQuery = true, value = "select id from word where user_id = :userId order by random() limit :limit")
	List<UUID> anyRandom(@Param("userId") UUID userId, @Param("limit") int limit);

	@Query(nativeQuery = true, value = "select count(*) from word where user_id = :userId")
	long countAll(@Param("userId") UUID userId);

	@Query(nativeQuery = true, value = """
			select id from word where user_id = :userId and category_id = :categoryId order by random() limit :limit
			""")
	List<UUID> inCategoryRandom(@Param("userId") UUID userId, @Param("categoryId") UUID categoryId,
			@Param("limit") int limit);

	// --- Danh mục ---

	/** Mọi danh mục của người dùng kèm tổng số từ và số từ đến hạn trước {@code before}. */
	@Query(nativeQuery = true, value = """
			select c.id as categoryId, c.name as categoryName,
			       count(w.id) as total, count(w.id) filter (where w.next_review_at < :before) as due
			from category c left join word w on w.category_id = c.id and w.user_id = c.user_id
			where c.user_id = :userId
			group by c.id, c.name, c.created_at
			order by c.created_at desc, lower(c.name)
			""")
	List<CategoryCountRow> categoryCounts(@Param("userId") UUID userId, @Param("before") Instant before);

	@Query(nativeQuery = true, value = "select name from category where id = :categoryId and user_id = :userId")
	Optional<String> categoryName(@Param("userId") UUID userId, @Param("categoryId") UUID categoryId);

	interface CategoryCountRow {

		UUID getCategoryId();

		String getCategoryName();

		long getTotal();

		long getDue();

	}

}
