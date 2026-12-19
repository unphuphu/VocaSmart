package com.vocasmart.review;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.domain.review.WordStatus;
import com.vocasmart.lesson.LessonService;
import com.vocasmart.review.ReviewWordRepository.CategoryCountRow;
import com.vocasmart.review.dto.CreateSessionRequest;
import com.vocasmart.review.dto.CurrentItem;
import com.vocasmart.review.dto.ItemSummary;
import com.vocasmart.review.dto.ReviewSessionView;
import com.vocasmart.review.dto.ScopeOption;
import com.vocasmart.review.dto.SessionStats;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;

/** Tạo phiên ôn tập và đọc trạng thái phiên (kiến trúc mục 5.4, 7.7). */
@Service
public class ReviewSessionService {

	/** Tối đa 50 từ mỗi phiên. */
	public static final int MAX_ITEMS = 50;

	/** Chế độ "Từ mới ngẫu nhiên" lấy 10 từ. */
	public static final int RANDOM_ITEMS = 10;

	/** "Theo tuần" = hôm nay và 6 ngày trước. */
	static final int WEEK_DAYS = 7;

	static final int UPCOMING = 3;

	private final ReviewSessionRepository sessions;

	private final ReviewSessionItemRepository items;

	private final ReviewWordRepository wordQueries;

	private final AppUserRepository users;

	private final UserTimeService userTime;

	private final Clock clock;

	private final LessonService lessons;

	ReviewSessionService(ReviewSessionRepository sessions, ReviewSessionItemRepository items,
			ReviewWordRepository wordQueries, AppUserRepository users, UserTimeService userTime, Clock clock,
			LessonService lessons) {
		this.sessions = sessions;
		this.items = items;
		this.wordQueries = wordQueries;
		this.users = users;
		this.userTime = userTime;
		this.clock = clock;
		this.lessons = lessons;
	}

	/** Các lựa chọn ở ô "Phạm vi" của một chế độ, kèm số từ phiên sẽ có. */
	@Transactional(readOnly = true)
	public List<ScopeOption> scopes(UUID userId, ReviewMode mode) {
		Day day = day(zone(userId));
		List<ScopeOption> options = new ArrayList<>();
		switch (mode) {
			case FLASHCARD -> dueOptions(userId, day, options);
			case DAILY -> {
				options.add(new ScopeOption(ReviewScope.LEARNED_TODAY, null, null,
						cap(wordQueries.countLearnedSince(userId, day.startOfToday()), MAX_ITEMS)));
				dueOptions(userId, day, options);
			}
			case WEEKLY -> options.add(new ScopeOption(ReviewScope.ALL, null, null,
					cap(wordQueries.countAddedOrWrongSince(userId, day.weekStart()), MAX_ITEMS)));
			case RANDOM -> options
				.add(new ScopeOption(ReviewScope.ALL, null, null, cap(wordQueries.countAll(userId), RANDOM_ITEMS)));
			case CATEGORY -> wordQueries.categoryCounts(userId, day.startOfTomorrow())
				.forEach(c -> options.add(new ScopeOption(ReviewScope.CATEGORY, c.getCategoryId(),
						c.getCategoryName(), cap(c.getTotal(), MAX_ITEMS))));
		}
		return options;
	}

	private void dueOptions(UUID userId, Day day, List<ScopeOption> options) {
		options.add(new ScopeOption(ReviewScope.DUE_TODAY, null, null,
				cap(wordQueries.countDue(userId, day.startOfTomorrow()), MAX_ITEMS)));
		for (CategoryCountRow c : wordQueries.categoryCounts(userId, day.startOfTomorrow())) {
			options.add(new ScopeOption(ReviewScope.DUE_TODAY, c.getCategoryId(), c.getCategoryName(),
					cap(c.getDue(), MAX_ITEMS)));
		}
	}

	/**
	 * Tạo phiên mới: chọn từ, "chụp" vào item, phiên dở cũ thành {@code ABANDONED}. Phạm vi rỗng ⇒ không tạo phiên,
	 * không đụng phiên dở, trả view rỗng.
	 */
	@Transactional
	public ReviewSessionView create(UUID userId, CreateSessionRequest request) {
		// Khóa dòng tài khoản: hai yêu cầu song song không cùng tạo phiên IN_PROGRESS (kiến trúc mục 6.3).
		AppUser user = users.lockById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
		ReviewMode mode = request.mode();
		ReviewScope scope = request.scope();
		UUID categoryId = request.categoryId();
		UUID lessonId = request.lessonId();
		validateScope(mode, scope, categoryId, lessonId);
		String categoryName = categoryId == null ? null
				: wordQueries.categoryName(userId, categoryId).orElseThrow(ApiException::notFound);
		Integer lessonSession = lessonId == null ? null
				: wordQueries.lessonSession(userId, lessonId).orElseThrow(ApiException::notFound);

		List<UUID> wordIds = selectWords(userId, mode, scope, categoryId, lessonId, day(user.zone()));
		if (lessonId != null && !wordIds.isEmpty()) {
			// Ôn theo buổi (Q63): buổi Chưa học thành Đang học.
			lessons.markStarted(userId, lessonId);
		}
		if (wordIds.isEmpty()) {
			return new ReviewSessionView(null, mode, scope, categoryId, categoryName, null, 0, 0, 0, null, List.of(),
					List.of(), stats(List.of()), lessonId, lessonSession);
		}
		return view(start(userId, mode, scope, categoryId, lessonId, null, wordIds), categoryName);
	}

	/** Mở phiên mới chứa {@code wordIds} theo thứ tự; dùng chung cho tạo phiên và ôn lại từ sai. */
	ReviewSession start(UUID userId, ReviewMode mode, ReviewScope scope, UUID categoryId, UUID lessonId,
			UUID parentSessionId, List<UUID> wordIds) {
		sessions.abandonInProgress(userId, SessionStatus.IN_PROGRESS, SessionStatus.ABANDONED);
		ReviewSession session = sessions.saveAndFlush(
				new ReviewSession(userId, mode, scope, categoryId, lessonId, parentSessionId, clock.instant()));
		items.saveAll(IntStream.range(0, wordIds.size())
			.mapToObj(i -> new ReviewSessionItem(session.getId(), wordIds.get(i), i))
			.toList());
		return session;
	}

	@Transactional(readOnly = true)
	public Optional<ReviewSessionView> active(UUID userId) {
		return sessions.findByUserIdAndStatus(userId, SessionStatus.IN_PROGRESS).map(this::view);
	}

	@Transactional(readOnly = true)
	public ReviewSessionView get(UUID userId, UUID sessionId) {
		return view(sessions.findByIdAndUserId(sessionId, userId).orElseThrow(ApiException::notFound));
	}

	/**
	 * Tổ hợp chế độ/phạm vi hợp lệ theo bảng 7.7; sai ⇒ 400 {@code errors.scope = "InvalidForMode"}. Phạm vi
	 * {@code LESSON} (Phase 9) dùng với Flashcard và Gõ nghĩa ({@code DAILY}), cần {@code lessonId}, không kèm danh mục.
	 */
	static void validateScope(ReviewMode mode, ReviewScope scope, UUID categoryId, UUID lessonId) {
		boolean lessonScope = scope == ReviewScope.LESSON && categoryId == null;
		boolean valid = switch (mode) {
			case FLASHCARD -> scope == ReviewScope.DUE_TODAY || lessonScope;
			case DAILY -> scope == ReviewScope.DUE_TODAY || (scope == ReviewScope.LEARNED_TODAY && categoryId == null)
					|| lessonScope;
			case WEEKLY, RANDOM -> scope == ReviewScope.ALL && categoryId == null;
			case CATEGORY -> scope == ReviewScope.CATEGORY;
		};
		if (!valid) {
			throw new ApiException(ErrorCode.VALIDATION_ERROR, Map.of("errors", Map.of("scope", "InvalidForMode")));
		}
		if (mode == ReviewMode.CATEGORY && categoryId == null) {
			throw new ApiException(ErrorCode.VALIDATION_ERROR, Map.of("errors", Map.of("categoryId", "NotNull")));
		}
		if (scope == ReviewScope.LESSON && lessonId == null) {
			throw new ApiException(ErrorCode.VALIDATION_ERROR, Map.of("errors", Map.of("lessonId", "NotNull")));
		}
	}

	private List<UUID> selectWords(UUID userId, ReviewMode mode, ReviewScope scope, UUID categoryId, UUID lessonId,
			Day day) {
		if (scope == ReviewScope.LESSON) {
			return mode == ReviewMode.FLASHCARD ? wordQueries.inLessonByNextReview(userId, lessonId, MAX_ITEMS)
					: wordQueries.inLessonRandom(userId, lessonId, MAX_ITEMS);
		}
		return switch (mode) {
			case FLASHCARD -> categoryId == null
					? wordQueries.dueOldestFirst(userId, day.startOfTomorrow(), MAX_ITEMS)
					: wordQueries.dueInCategoryOldestFirst(userId, categoryId, day.startOfTomorrow(), MAX_ITEMS);
			case DAILY -> {
				if (scope == ReviewScope.LEARNED_TODAY) {
					yield wordQueries.learnedSince(userId, day.startOfToday(), MAX_ITEMS);
				}
				yield categoryId == null ? wordQueries.dueRandom(userId, day.startOfTomorrow(), MAX_ITEMS)
						: wordQueries.dueInCategoryRandom(userId, categoryId, day.startOfTomorrow(), MAX_ITEMS);
			}
			case WEEKLY -> wordQueries.addedOrWrongSince(userId, day.weekStart(), MAX_ITEMS);
			case RANDOM -> wordQueries.anyRandom(userId, RANDOM_ITEMS);
			case CATEGORY -> wordQueries.inCategoryRandom(userId, categoryId, MAX_ITEMS);
		};
	}

	ReviewSessionView view(ReviewSession session) {
		String categoryName = session.getScopeCategoryId() == null ? null
				: wordQueries.categoryName(session.getUserId(), session.getScopeCategoryId()).orElse(null);
		return view(session, categoryName);
	}

	private ReviewSessionView view(ReviewSession session, String categoryName) {
		List<SessionItemRow> rows = sessions.findItemRows(session.getId(), session.getUserId());
		List<SessionItemRow> pending = rows.stream().filter(r -> !r.isAnswered()).toList();
		SessionItemRow current = pending.isEmpty() ? null : pending.getFirst();
		int answered = rows.size() - pending.size();
		List<String> upcoming = pending.stream().skip(1).limit(UPCOMING).map(SessionItemRow::getTerm).toList();
		List<ItemSummary> summaries = rows.stream()
			.map(r -> new ItemSummary(r.getItemId(), r.getPosition(), r.getTerm(), r.isAnswered(), r.getCorrect()))
			.toList();
		int position = current == null ? rows.size() : answered + 1;
		Integer lessonSession = session.getScopeLessonId() == null ? null
				: wordQueries.lessonSession(session.getUserId(), session.getScopeLessonId()).orElse(null);
		return new ReviewSessionView(session.getId(), session.getMode(), session.getScope(),
				session.getScopeCategoryId(), categoryName, session.getStatus(), rows.size(), answered, position,
				current == null ? null : currentItem(current, session.isFlashcard()), upcoming, summaries, stats(rows),
				session.getScopeLessonId(), lessonSession);
	}

	private static CurrentItem currentItem(SessionItemRow r, boolean flashcard) {
		return new CurrentItem(r.getItemId(), r.getPosition(), r.getTerm(), r.getPartOfSpeech(), r.getCategoryName(),
				r.getExample(), flashcard ? r.getMeaning() : null, flashcard ? r.getExampleMeaning() : null);
	}

	static SessionStats stats(List<SessionItemRow> rows) {
		int answered = 0;
		int correct = 0;
		int mastered = 0;
		int needsReview = 0;
		int notRemembered = 0;
		for (SessionItemRow r : rows) {
			if (!r.isAnswered()) {
				continue;
			}
			answered++;
			if (Boolean.TRUE.equals(r.getCorrect())) {
				correct++;
			}
			switch (WordStatus.of(r.getBoxAfter() == null ? 0 : r.getBoxAfter())) {
				case MASTERED -> mastered++;
				case NEEDS_REVIEW -> needsReview++;
				case NOT_REMEMBERED -> notRemembered++;
			}
		}
		int percent = answered == 0 ? 0 : correct * 100 / answered;
		return new SessionStats(answered, correct, percent, mastered, needsReview, notRemembered);
	}

	private ZoneId zone(UUID userId) {
		return users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
	}

	private Day day(ZoneId zone) {
		LocalDate today = userTime.today(zone);
		return new Day(userTime.startOfDay(today, zone), userTime.startOfDay(today.plusDays(1), zone),
				userTime.startOfDay(today.minusDays(WEEK_DAYS - 1), zone));
	}

	private static long cap(long count, int max) {
		return Math.min(count, max);
	}

	/** Các mốc thời gian của "hôm nay" theo múi giờ người dùng. */
	private record Day(Instant startOfToday, Instant startOfTomorrow, Instant weekStart) {
	}

}
