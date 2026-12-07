package com.vocasmart.shadowing;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/** Câu của bài Shadowing: dữ liệu chung, chỉ đọc (kiến trúc mục 4.4). */
interface ShadowingSentenceRepository extends Repository<ShadowingSentence, UUID> {

	List<ShadowingSentence> findByLessonIdOrderByPosition(UUID lessonId);

}
