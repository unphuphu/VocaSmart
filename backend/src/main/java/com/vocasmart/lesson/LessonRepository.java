package com.vocasmart.lesson;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

/** Buổi học của người dùng (V9). Mọi method có {@code userId} (kiến trúc mục 6.3). */
interface LessonRepository extends UserOwnedRepository<Lesson, UUID> {

	Optional<Lesson> findByUserIdAndSessionNumber(UUID userId, int sessionNumber);

	List<Lesson> findByUserIdAndIdIn(UUID userId, Collection<UUID> ids);

	List<Lesson> findByUserIdOrderBySessionNumberAsc(UUID userId);

	/**
	 * Mọi buổi của người dùng kèm số liệu, theo số buổi tăng dần (một truy vấn, không N+1). {@code zone}: múi giờ người
	 * dùng (ngày luyện tập gần nhất).
	 */
	@Query(nativeQuery = true, value = """
			select l.id as id, l.session_number as sessionNumber, l.title as title,
			       cast(l.studied_from as text) as studiedFrom, cast(l.studied_to as text) as studiedTo,
			       l.status as status,
			       (select count(*) from word w where w.lesson_id = l.id and w.user_id = l.user_id) as wordCount,
			       (select count(*) from word w where w.lesson_id = l.id and w.user_id = l.user_id
			                                     and w.box >= 3) as masteredCount,
			       (select count(*) from word w where w.lesson_id = l.id and w.user_id = l.user_id
			                                     and w.next_review_at < :before) as dueCount,
			       (select count(*) from grammar_topic g where g.lesson_id = l.id
			                                              and g.owner_user_id = l.user_id) as grammarCount,
			       (select count(*) from lesson_tense lt where lt.lesson_id = l.id) as tenseCount,
			       l.practice_best_percent as practiceBestPercent,
			       cast(cast(l.practiced_at at time zone :zone as date) as text) as lastPracticedOn
			from lesson l
			where l.user_id = :userId
			order by l.session_number
			""")
	List<LessonStats> findStats(@Param("userId") UUID userId, @Param("before") Instant before,
			@Param("zone") String zone);

	/** Liên kết buổi với một thì hệ thống; đã có thì bỏ qua. Chỉ liên kết buổi của chính {@code userId}. */
	@Modifying
	@Query(nativeQuery = true, value = """
			insert into lesson_tense (lesson_id, topic_id)
			select l.id, t.id from lesson l, grammar_topic t
			where l.id = :lessonId and l.user_id = :userId and t.id = :topicId and t.kind = 'TENSE'
			on conflict do nothing
			""")
	int linkTense(@Param("userId") UUID userId, @Param("lessonId") UUID lessonId, @Param("topicId") UUID topicId);

	/** Số từ và cấu trúc cá nhân còn gắn với buổi (để biết buổi đã rỗng sau khi hoàn tác chưa). */
	@Query(nativeQuery = true, value = """
			select (select count(*) from word w where w.lesson_id = :lessonId and w.user_id = :userId)
			     + (select count(*) from grammar_topic g where g.lesson_id = :lessonId and g.owner_user_id = :userId)
			""")
	long countContent(@Param("userId") UUID userId, @Param("lessonId") UUID lessonId);

}
