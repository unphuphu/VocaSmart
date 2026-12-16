package com.vocasmart.grammar;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

/**
 * Thì hệ thống và cấu trúc cá nhân. {@code findByIdAndUserId} chỉ tìm thấy cấu trúc {@code CUSTOM} của chính
 * {@code userId} (thì hệ thống có {@code owner_user_id = null}). Các truy vấn đọc trả mọi thì và cấu trúc của
 * {@code userId}, kèm trạng thái học của {@code userId} (không có dòng ⇒ {@code NOT_STARTED}). Bài học chi tiết
 * ({@code details}) dài nên chỉ {@code findVisibleById} nạp; danh sách luôn trả {@code null}.
 */
interface GrammarTopicRepository extends UserOwnedRepository<GrammarTopic, UUID> {

	long countByUserId(UUID userId);

	/** Cấu trúc cá nhân của một buổi học, kèm bài học chi tiết và trạng thái học (PRD 4.12). */
	@Query(nativeQuery = true, value = """
			select t.id as id, t.kind as kind, t.title_vi as titleVi, t.title_en as titleEn, t.formula as formula,
			       t.description as description, t.example as example, t.details as details,
			       coalesce(p.status, 'NOT_STARTED') as status
			from grammar_topic t
			left join grammar_progress p on p.topic_id = t.id and p.user_id = :userId
			where t.owner_user_id = :userId and t.lesson_id = :lessonId
			order by t.created_at, t.id
			""")
	List<GrammarTopicRow> findInLesson(@Param("userId") UUID userId, @Param("lessonId") UUID lessonId);

	/** Thì hệ thống liên kết với một buổi học của {@code userId} (không kèm bài học chi tiết). */
	@Query(nativeQuery = true, value = """
			select t.id as id, t.kind as kind, t.title_vi as titleVi, t.title_en as titleEn, t.formula as formula,
			       t.description as description, t.example as example, cast(null as text) as details,
			       coalesce(p.status, 'NOT_STARTED') as status
			from lesson_tense lt
			join lesson l on l.id = lt.lesson_id and l.user_id = :userId
			join grammar_topic t on t.id = lt.topic_id and t.kind = 'TENSE'
			left join grammar_progress p on p.topic_id = t.id and p.user_id = :userId
			where lt.lesson_id = :lessonId
			order by t.sort_order
			""")
	List<GrammarTopicRow> findTensesOfLesson(@Param("userId") UUID userId, @Param("lessonId") UUID lessonId);

	/** Mọi cấu trúc cá nhân của người dùng (thì hệ thống có {@code owner_user_id = null} nên không có ở đây). */
	List<GrammarTopic> findByUserId(UUID userId);

	List<GrammarTopic> findByUserIdAndImportBatchId(UUID userId, UUID importBatchId);

	@Query(nativeQuery = true, value = """
			select t.id as id, t.kind as kind, t.title_vi as titleVi, t.title_en as titleEn, t.formula as formula,
			       t.description as description, t.example as example,
			       cast(null as text) as details,
			       coalesce(p.status, 'NOT_STARTED') as status
			from grammar_topic t
			left join grammar_progress p on p.topic_id = t.id and p.user_id = :userId
			where (:kind = 'TENSE' and t.kind = 'TENSE')
			   or (:kind = 'CUSTOM' and t.kind = 'CUSTOM' and t.owner_user_id = :userId)
			order by t.sort_order, t.created_at desc, t.id
			""")
	List<GrammarTopicRow> findVisible(@Param("userId") UUID userId, @Param("kind") String kind);

	@Query(nativeQuery = true, value = """
			select t.id as id, t.kind as kind, t.title_vi as titleVi, t.title_en as titleEn, t.formula as formula,
			       t.description as description, t.example as example, t.details as details,
			       coalesce(p.status, 'NOT_STARTED') as status
			from grammar_topic t
			left join grammar_progress p on p.topic_id = t.id and p.user_id = :userId
			where t.id = :id and (t.kind = 'TENSE' or t.owner_user_id = :userId)
			""")
	Optional<GrammarTopicRow> findVisibleById(@Param("id") UUID id, @Param("userId") UUID userId);

	@Query(nativeQuery = true, value = """
			select count(*) filter (where kind = 'TENSE') as tenses,
			       count(*) filter (where kind = 'CUSTOM') as structures
			from grammar_topic
			where kind = 'TENSE' or owner_user_id = :userId
			""")
	GrammarCounts countVisible(@Param("userId") UUID userId);

}
