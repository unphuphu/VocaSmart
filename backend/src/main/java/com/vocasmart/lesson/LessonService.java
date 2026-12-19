package com.vocasmart.lesson;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.grammar.GrammarService;
import com.vocasmart.lesson.dto.LessonDetail;
import com.vocasmart.lesson.dto.LessonListResponse;
import com.vocasmart.lesson.dto.LessonSummary;
import com.vocasmart.lesson.dto.Roadmap;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;
import com.vocasmart.vocabulary.WordService;
import com.vocasmart.vocabulary.dto.WordResponse;

/** Buổi học của lộ trình (PRD 4.12, kiến trúc mục 4.4, Q60). */
@Service
public class LessonService {

	private final LessonRepository lessons;

	private final WordService words;

	private final GrammarService grammar;

	private final AppUserRepository users;

	private final UserTimeService userTime;

	private final Clock clock;

	/** Tổng số buổi của lộ trình (kiến trúc mục 4.5, Q60). */
	private final int roadmapSessions;

	LessonService(LessonRepository lessons, WordService words, GrammarService grammar, AppUserRepository users,
			UserTimeService userTime, Clock clock,
			@Value("${vocasmart.lessons.roadmap-sessions:90}") int roadmapSessions) {
		this.lessons = lessons;
		this.words = words;
		this.grammar = grammar;
		this.users = users;
		this.userTime = userTime;
		this.clock = clock;
		this.roadmapSessions = roadmapSessions;
	}

	// ------------------------------------------------------------------ đọc (PRD 4.12)

	/** Danh sách buổi (lọc theo trạng thái nếu có), số buổi theo chip và lộ trình. */
	@Transactional(readOnly = true)
	public LessonListResponse list(UUID userId, LessonStatus filter) {
		List<LessonSummary> all = summaries(userId);
		long notStarted = all.stream().filter(l -> l.status() == LessonStatus.NOT_STARTED).count();
		long inProgress = all.stream().filter(l -> l.status() == LessonStatus.IN_PROGRESS).count();
		long done = all.stream().filter(l -> l.status() == LessonStatus.DONE).count();
		List<LessonSummary> items = filter == null ? all : all.stream().filter(l -> l.status() == filter).toList();
		return new LessonListResponse(items, new LessonListResponse.Counts(all.size(), notStarted, inProgress, done),
				roadmap(all, roadmapSessions));
	}

	/** Một buổi đầy đủ: từ theo danh mục, cấu trúc kèm bài học chi tiết, thì liên kết. Buổi chưa nhập ⇒ 404. */
	@Transactional(readOnly = true)
	public LessonDetail get(UUID userId, int session) {
		List<LessonSummary> all = summaries(userId);
		LessonSummary summary = all.stream()
			.filter(l -> l.session() == session)
			.findFirst()
			.orElseThrow(ApiException::notFound);
		Lesson lesson = lessons.findByUserIdAndSessionNumber(userId, session).orElseThrow(ApiException::notFound);
		Integer prev = all.stream()
			.map(LessonSummary::session)
			.filter(s -> s < session)
			.reduce((a, b) -> b)
			.orElse(null);
		Integer next = all.stream().map(LessonSummary::session).filter(s -> s > session).findFirst().orElse(null);

		Map<UUID, LessonDetail.Topic> topics = new LinkedHashMap<>();
		for (WordResponse word : words.listInLesson(userId, lesson.getId())) {
			topics.computeIfAbsent(word.categoryId(),
					id -> new LessonDetail.Topic(id, word.categoryName(), new ArrayList<>()))
				.words()
				.add(word);
		}
		return new LessonDetail(lesson.getId(), summary, prev, next, List.copyOf(topics.values()),
				grammar.listInLesson(userId, lesson.getId()), grammar.tensesOfLesson(userId, lesson.getId()));
	}

	/** Id của buổi theo số buổi (luyện tập theo buổi); chưa nhập ⇒ 404. */
	@Transactional(readOnly = true)
	public UUID lessonId(UUID userId, int session) {
		return lessons.findByUserIdAndSessionNumber(userId, session)
			.map(Lesson::getId)
			.orElseThrow(ApiException::notFound);
	}

	@Transactional
	public LessonSummary updateStatus(UUID userId, int session, LessonStatus status) {
		Lesson lesson = lessons.findByUserIdAndSessionNumber(userId, session).orElseThrow(ApiException::notFound);
		lesson.changeStatus(status, clock.instant());
		lessons.saveAndFlush(lesson);
		return summaries(userId).stream().filter(l -> l.session() == session).findFirst().orElseThrow();
	}

	/** Mở bộ luyện tập hoặc phiên ôn của buổi (Q63): buổi *Chưa học* thành *Đang học*. Buổi không có ⇒ 404. */
	@Transactional
	public void markStarted(UUID userId, UUID lessonId) {
		Lesson lesson = lessons.findByIdAndUserId(lessonId, userId).orElseThrow(ApiException::notFound);
		if (lesson.start(clock.instant())) {
			lessons.saveAndFlush(lesson);
		}
	}

	/**
	 * Ghi kết quả bộ luyện tập đã làm xong (Q63): điểm cao nhất, ngày luyện tập; {@code passed} ⇒ buổi *Đã học*.
	 *
	 * @return {@code true} nếu trạng thái buổi đổi
	 */
	@Transactional
	public boolean recordPractice(UUID userId, int session, int percent, boolean passed) {
		Lesson lesson = lessons.findByUserIdAndSessionNumber(userId, session).orElseThrow(ApiException::notFound);
		boolean changed = lesson.recordPractice(percent, passed, clock.instant());
		lessons.saveAndFlush(lesson);
		return changed;
	}

	/** Trạng thái hiện tại của buổi. Buổi không có ⇒ 404. */
	@Transactional(readOnly = true)
	public LessonStatus status(UUID userId, int session) {
		return lessons.findByUserIdAndSessionNumber(userId, session)
			.map(Lesson::getStatus)
			.orElseThrow(ApiException::notFound);
	}

	/** Xóa buổi; từ và cấu trúc giữ nguyên ({@code lesson_id} thành null, V9). */
	@Transactional
	public void delete(UUID userId, int session) {
		lessons.delete(lessons.findByUserIdAndSessionNumber(userId, session).orElseThrow(ApiException::notFound));
	}

	private List<LessonSummary> summaries(UUID userId) {
		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		return lessons.findStats(userId, userTime.startOfTomorrow(zone), zone.getId())
			.stream()
			.map(LessonService::toSummary)
			.toList();
	}

	static LessonSummary toSummary(LessonStats s) {
		int percent = s.getWordCount() == 0 ? 0 : (int) (s.getMasteredCount() * 100 / s.getWordCount());
		return new LessonSummary(s.getSessionNumber(), s.getTitle(), date(s.getStudiedFrom()), date(s.getStudiedTo()),
				LessonStatus.valueOf(s.getStatus()), s.getWordCount(), s.getMasteredCount(), percent, s.getDueCount(),
				s.getGrammarCount(), s.getTenseCount(), s.getPracticeBestPercent(), date(s.getLastPracticedOn()));
	}

	/**
	 * Lộ trình suy ra từ các buổi đã nhập (kiến trúc mục 4.5): đang học là buổi lớn nhất chưa *Đã học*, nếu mọi buổi
	 * đã học thì buổi lớn nhất; tiếp theo là buổi lớn nhất + 1, không quá tổng số buổi. Học tiếp (Q63) là buổi nhỏ nhất
	 * *Đang học*, không có thì buổi nhỏ nhất *Chưa học*.
	 */
	static Roadmap roadmap(List<LessonSummary> sorted, int total) {
		if (sorted.isEmpty()) {
			return new Roadmap(null, null, 1, 0, 0, total, null, null);
		}
		LessonSummary last = sorted.getLast();
		LessonSummary current = sorted.reversed()
			.stream()
			.filter(l -> l.status() != LessonStatus.DONE)
			.findFirst()
			.orElse(last);
		long done = sorted.stream().filter(l -> l.status() == LessonStatus.DONE).count();
		Integer next = last.session() >= total ? null : last.session() + 1;
		LessonSummary resume = sorted.stream()
			.filter(l -> l.status() == LessonStatus.IN_PROGRESS)
			.findFirst()
			.or(() -> sorted.stream().filter(l -> l.status() == LessonStatus.NOT_STARTED).findFirst())
			.orElse(null);
		return new Roadmap(current.session(), current.title(), next, done, sorted.size(), total,
				resume == null ? null : resume.session(), resume == null ? null : resume.title());
	}

	private static LocalDate date(String value) {
		return value == null ? null : LocalDate.parse(value);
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
