package com.vocasmart.lesson;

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
