package com.vocasmart.shadowing;

import java.util.Optional;
import java.util.UUID;

import com.vocasmart.common.persistence.UserOwnedRepository;

/** Lượt luyện Shadowing của người dùng (kiến trúc mục 6.3): mọi method lọc theo {@code userId}. */
interface ShadowingAttemptRepository extends UserOwnedRepository<ShadowingAttempt, UUID> {

	/** Lượt gần nhất của người dùng ở một bài (dùng index {@code (user_id, lesson_id, created_at desc)}). */
	Optional<ShadowingAttempt> findFirstByUserIdAndLessonIdOrderByCreatedAtDesc(UUID userId, UUID lessonId);

}
