package com.vocasmart.lesson;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Buổi học của lộ trình (PRD 4.12, kiến trúc mục 4.4, Q60). */
@Service
public class LessonService {

	private final LessonRepository lessons;

	private final Clock clock;

	LessonService(LessonRepository lessons, Clock clock) {
		this.lessons = lessons;
		this.clock = clock;
	}

	/**
	 * Buổi học cho một lần nhập: chưa có ⇒ tạo; đã có ⇒ gộp (đổi tiêu đề nếu file có chủ đề, mở rộng khoảng ngày học).
	 * {@code title} rỗng (phần TIẾP chỉ có ngữ pháp) ⇒ giữ tiêu đề cũ, buổi mới thì đặt "Buổi N".
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public Lesson upsertForImport(UUID userId, int session, String title, LocalDate from, LocalDate to) {
		String cleanTitle = title == null || title.isBlank() ? null : truncate(title.strip());
		return lessons.findByUserIdAndSessionNumber(userId, session).map(lesson -> {
			lesson.mergeImport(cleanTitle == null ? lesson.getTitle() : cleanTitle, from, to, clock.instant());
			return lessons.saveAndFlush(lesson);
		})
			.orElseGet(() -> lessons.saveAndFlush(new Lesson(userId, session,
					cleanTitle == null ? "Buổi " + session : cleanTitle, from, to, clock.instant())));
	}

	@Transactional(readOnly = true)
	public boolean exists(UUID userId, int session) {
		return lessons.findByUserIdAndSessionNumber(userId, session).isPresent();
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void linkTenses(UUID userId, UUID lessonId, Collection<UUID> tenseIds) {
		tenseIds.forEach(tense -> lessons.linkTense(userId, lessonId, tense));
	}

	/** Xóa buổi nếu không còn từ hay cấu trúc nào gắn với nó (sau khi hoàn tác một lần nhập). */
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean deleteIfEmpty(UUID userId, UUID lessonId) {
		return lessons.findByIdAndUserId(lessonId, userId).filter(l -> lessons.countContent(userId, l.getId()) == 0)
			.map(lesson -> {
				lessons.delete(lesson);
				return true;
			})
			.orElse(false);
	}

	/** Số buổi theo mã buổi, cho lịch sử nhập. */
	@Transactional(readOnly = true)
	public Map<UUID, Integer> sessionNumbers(UUID userId, Collection<UUID> lessonIds) {
		if (lessonIds.isEmpty()) {
			return Map.of();
		}
		return lessons.findByUserIdAndIdIn(userId, lessonIds)
			.stream()
			.collect(Collectors.toMap(Lesson::getId, Lesson::getSessionNumber));
	}

	@Transactional(readOnly = true)
	public Map<Integer, Lesson> bySession(UUID userId) {
		List<Lesson> all = lessons.findByUserIdOrderBySessionNumberAsc(userId);
		return all.stream().collect(Collectors.toMap(Lesson::getSessionNumber, Function.identity()));
	}

	private static String truncate(String title) {
		return title.length() <= Lesson.TITLE_MAX ? title : title.substring(0, Lesson.TITLE_MAX - 1).strip() + "…";
	}

}
