package com.vocasmart.shadowing;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/**
 * Bài Shadowing là dữ liệu chung (không thuộc người dùng, kiến trúc mục 4.4) nên không kế thừa
 * {@code UserOwnedRepository}. Chỉ đọc: bài được seed bằng migration.
 */
interface ShadowingLessonRepository extends Repository<ShadowingLesson, UUID> {

	Optional<ShadowingLesson> findById(UUID id);

	List<ShadowingLesson> findByTopicOrderBySortOrder(ShadowingTopic topic);

	/** Mọi bài; service sắp lại theo thứ tự chủ đề của {@link ShadowingTopic} (không phải thứ tự chữ cái). */
	List<ShadowingLesson> findAllByOrderBySortOrder();

}
