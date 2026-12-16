package com.vocasmart.vocabulary;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

interface WordRepository extends UserOwnedRepository<Word, UUID> {

	long countByUserId(UUID userId);

	List<Word> findByUserIdAndCategoryId(UUID userId, UUID categoryId);

	/** Từ của một buổi học, theo thứ tự đã nhập (Phase 9). */
	List<Word> findByUserIdAndLessonIdOrderByCreatedAtAscIdAsc(UUID userId, UUID lessonId);

	List<Word> findByUserIdAndImportBatchId(UUID userId, UUID importBatchId);

	boolean existsByUserIdAndCategoryIdAndTermIgnoreCase(UUID userId, UUID categoryId, String term);

	boolean existsByUserIdAndCategoryIdAndTermIgnoreCaseAndIdNot(UUID userId, UUID categoryId, String term, UUID id);

	/**
	 * Từ trong một danh mục, mới nhất trước. {@code pattern} null ⇒ không lọc; có giá trị ⇒ khớp một phần từ hoặc nghĩa,
	 * không phân biệt hoa thường và dấu (dùng index trigram trên {@code immutable_unaccent(lower(...))}).
	 */
	@Query(nativeQuery = true, value = """
			select w.* from word w
			where w.user_id = :userId and w.category_id = :categoryId
			  and (cast(:pattern as text) is null
			       or public.immutable_unaccent(lower(w.term)) like public.immutable_unaccent(cast(:pattern as text)) escape '\\'
			       or public.immutable_unaccent(lower(w.meaning_text)) like public.immutable_unaccent(cast(:pattern as text)) escape '\\')
			order by w.created_at desc, w.id desc
			""", countQuery = """
			select count(*) from word w
			where w.user_id = :userId and w.category_id = :categoryId
			  and (cast(:pattern as text) is null
			       or public.immutable_unaccent(lower(w.term)) like public.immutable_unaccent(cast(:pattern as text)) escape '\\'
			       or public.immutable_unaccent(lower(w.meaning_text)) like public.immutable_unaccent(cast(:pattern as text)) escape '\\')
			""")
	Page<Word> findInCategory(@Param("userId") UUID userId, @Param("categoryId") UUID categoryId,
			@Param("pattern") String pattern, Pageable pageable);

	@Query(nativeQuery = true,
			value = "select * from word where user_id = :userId order by created_at desc, id desc limit :limit")
	List<Word> findRecent(@Param("userId") UUID userId, @Param("limit") int limit);

}
