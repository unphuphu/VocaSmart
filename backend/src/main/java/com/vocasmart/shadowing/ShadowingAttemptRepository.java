package com.vocasmart.shadowing;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

/** Lượt luyện Shadowing của người dùng (kiến trúc mục 6.3): mọi method lọc theo {@code userId}. */
interface ShadowingAttemptRepository extends UserOwnedRepository<ShadowingAttempt, UUID> {

	/** Lượt gần nhất của người dùng ở một bài (dùng index {@code (user_id, lesson_id, created_at desc)}). */
	Optional<ShadowingAttempt> findFirstByUserIdAndLessonIdOrderByCreatedAtDescIdDesc(UUID userId, UUID lessonId);

	/** Lượt gần nhất của người dùng ở mỗi bài đã luyện, trong một truy vấn (danh sách bài). */
	@Query(nativeQuery = true, value = """
			select distinct on (lesson_id) *
			from shadowing_attempt
			where user_id = :userId
			order by lesson_id, created_at desc, id desc
			""")
	List<ShadowingAttempt> findLatestPerLessonByUserId(@Param("userId") UUID userId);

}
