package com.vocasmart.practice;

import java.util.List;
import java.util.UUID;

import com.vocasmart.common.persistence.UserOwnedRepository;

/** Bài tập soạn sẵn của người dùng (V10). */
interface LessonExerciseRepository extends UserOwnedRepository<LessonExercise, UUID> {

	List<LessonExercise> findByUserIdAndLessonIdOrderByPositionAscIdAsc(UUID userId, UUID lessonId);

}
