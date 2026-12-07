package com.vocasmart.shadowing;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Câu của bài Shadowing: dữ liệu chung, chỉ đọc (kiến trúc mục 4.4). */
interface ShadowingSentenceRepository extends Repository<ShadowingSentence, UUID> {

	List<ShadowingSentence> findByLessonIdOrderByPosition(UUID lessonId);

	/** Số câu và tổng độ dài của nhiều bài trong một truy vấn (danh sách bài, tránh N+1). */
	@Query("""
			select s.lessonId as lessonId, count(s) as sentenceCount, sum(s.durationMs) as durationMs
			from ShadowingSentence s
			where s.lessonId in :lessonIds
			group by s.lessonId""")
	List<LessonStats> statsByLessonIds(@Param("lessonIds") Collection<UUID> lessonIds);

	interface LessonStats {

		UUID getLessonId();

		long getSentenceCount();

		long getDurationMs();

	}

}
