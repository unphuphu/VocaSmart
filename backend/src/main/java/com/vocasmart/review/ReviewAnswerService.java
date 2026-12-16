package com.vocasmart.review;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.activity.ActivityService;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.domain.grading.AnswerGrader;
import com.vocasmart.domain.review.LeitnerScheduler;
import com.vocasmart.domain.review.ReviewOutcome;
import com.vocasmart.domain.review.ReviewResult;
import com.vocasmart.domain.review.WordStatus;
import com.vocasmart.review.ReviewWordRepository.AnswerWordRow;
import com.vocasmart.review.dto.AnswerRequest;
import com.vocasmart.review.dto.AnswerResult;
import com.vocasmart.review.dto.ReviewSessionView;
import com.vocasmart.review.dto.SessionSummary;
import com.vocasmart.review.dto.SummaryRow;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;

/** Trả lời câu ôn, bảng tổng hợp và "Ôn lại N từ sai" (kiến trúc mục 5.4, 7.2, 7.5). */
@Service
public class ReviewAnswerService {

	private final ReviewSessionRepository sessions;

	private final ReviewSessionItemRepository items;

	private final ReviewWordRepository wordQueries;

	private final ReviewSessionService sessionService;

	private final ActivityService activity;

	private final AppUserRepository users;

	private final UserTimeService userTime;

	private final Clock clock;

	ReviewAnswerService(ReviewSessionRepository sessions, ReviewSessionItemRepository items,
			ReviewWordRepository wordQueries, ReviewSessionService sessionService, ActivityService activity,
			AppUserRepository users, UserTimeService userTime, Clock clock) {
		this.sessions = sessions;
		this.items = items;
		this.wordQueries = wordQueries;
		this.sessionService = sessionService;
		this.activity = activity;
		this.users = users;
		this.userTime = userTime;
		this.clock = clock;
	}

	/**
	 * Chấm từ hiện tại, cập nhật hộp Leitner và ngày học trong cùng transaction. Chỉ nhận đúng item hiện tại của phiên
	 * đang làm; item đã trả lời hoặc không phải item hiện tại ⇒ {@code 409 ITEM_ALREADY_ANSWERED}.
	 */
	@Transactional
	public AnswerResult answer(UUID userId, UUID sessionId, AnswerRequest request) {
		ReviewSession session = sessions.lockByIdAndUserId(sessionId, userId).orElseThrow(ApiException::notFound);
		ReviewSessionItem item = items.findOwned(request.itemId(), sessionId, userId)
			.orElseThrow(ApiException::notFound);
		validateAnswerKind(session, request);
		List<ReviewSessionItem> pending = items.findUnanswered(sessionId, userId);
		if (session.getStatus() != SessionStatus.IN_PROGRESS || item.isAnswered() || pending.isEmpty()
				|| !pending.getFirst().getId().equals(item.getId())) {
			throw new ApiException(ErrorCode.ITEM_ALREADY_ANSWERED);
		}

		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		LocalDate today = userTime.today(zone);
		Instant now = clock.instant();
		AnswerWordRow word = wordQueries
			.lockForAnswer(userId, item.getWordId(), userTime.startOfDay(today.plusDays(1), zone),
					userTime.startOfDay(today, zone))
			.orElseThrow(ApiException::notFound);

		ReviewResult result = result(session, request, word.getMeaning());
		boolean correct = result == ReviewResult.TYPED_CORRECT || result == ReviewResult.FLASH_MASTERED;
		ReviewOutcome outcome = LeitnerScheduler.apply(word.getBox(), result, word.getDue(), today);
		if (outcome.scheduleChanged()) {
			wordQueries.reschedule(userId, item.getWordId(), outcome.newBox(),
					userTime.startOfDay(outcome.nextReviewDate(), zone), now);
		}
		else {
			wordQueries.markReviewed(userId, item.getWordId(), outcome.newBox(), now);
		}
		// Mỗi từ chỉ tính một lần mỗi ngày vào tiến độ ngày (kiến trúc mục 7.5).
		if (!word.getReviewedToday()) {
			activity.recordWordReviewed(userId, zone);
		}

		String answerText = session.isFlashcard() ? null : normalizeAnswer(request.answerText());
		item.answer(answerText, session.isFlashcard() ? request.flashcardRating() : null, correct, word.getBox(),
				outcome.newBox(), word.getDue(), now);
		items.saveAndFlush(item);
		if (pending.size() > 1) {
			session.moveTo(pending.get(1).getPosition());
		}
		else {
			session.moveTo(item.getPosition());
			session.complete(now);
		}
		sessions.saveAndFlush(session);

		ReviewSessionView view = sessionService.view(session);
		return new AnswerResult(correct, word.getMeaning(), word.getExample(), word.getExampleMeaning(),
				word.getBox(), outcome.newBox(), WordStatus.of(outcome.newBox()), view);
	}

	@Transactional(readOnly = true)
	public SessionSummary summary(UUID userId, UUID sessionId) {
		ReviewSession session = sessions.findByIdAndUserId(sessionId, userId).orElseThrow(ApiException::notFound);
		List<SessionItemRow> rows = sessions.findItemRows(sessionId, userId);
		List<SummaryRow> summaryRows = rows.stream().map(ReviewAnswerService::summaryRow).toList();
		int wrong = (int) rows.stream().filter(r -> Boolean.FALSE.equals(r.getCorrect())).count();
		ReviewSessionView view = sessionService.view(session);
		return new SessionSummary(session.getId(), session.getMode(), session.getScope(),
				session.getScopeCategoryId(), view.categoryName(), session.getStatus(), rows.size(),
				ReviewSessionService.stats(rows), wrong, summaryRows);
	}

	/**
	 * Phiên mới cùng chế độ từ các item trả lời sai, theo thứ tự cũ. Không có từ sai ⇒ không tạo phiên, trả view rỗng
	 * như phạm vi rỗng.
	 */
	@Transactional
	public ReviewSessionView retryWrong(UUID userId, UUID sessionId) {
		users.lockById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
		ReviewSession parent = sessions.findByIdAndUserId(sessionId, userId).orElseThrow(ApiException::notFound);
		List<UUID> wrong = sessions.findWrongWordIds(sessionId, userId);
		if (wrong.isEmpty()) {
			return new ReviewSessionView(null, parent.getMode(), parent.getScope(), parent.getScopeCategoryId(), null,
					null, 0, 0, 0, null, List.of(), List.of(), ReviewSessionService.stats(List.of()),
					parent.getScopeLessonId(), null);
		}
		return sessionService.view(sessionService.start(userId, parent.getMode(), parent.getScope(),
				parent.getScopeCategoryId(), parent.getScopeLessonId(), parent.getId(),
				wrong.stream().limit(ReviewSessionService.MAX_ITEMS).toList()));
	}

	/** Flashcard phải gửi {@code flashcardRating}; gõ nghĩa không được gửi nó. */
	private static void validateAnswerKind(ReviewSession session, AnswerRequest request) {
		if (session.isFlashcard() && request.flashcardRating() == null) {
			throw validation("flashcardRating", "NotNull");
		}
		if (!session.isFlashcard() && request.flashcardRating() != null) {
			throw validation("flashcardRating", "Null");
		}
	}

	private static ApiException validation(String field, String code) {
		return new ApiException(ErrorCode.VALIDATION_ERROR, Map.of("errors", Map.of(field, code)));
	}

	private static ReviewResult result(ReviewSession session, AnswerRequest request, String meaning) {
		if (session.isFlashcard()) {
			return switch (request.flashcardRating()) {
				case MASTERED -> ReviewResult.FLASH_MASTERED;
				case NEED_REVIEW -> ReviewResult.FLASH_NEED_REVIEW;
				case NOT_REMEMBERED -> ReviewResult.FLASH_NOT_REMEMBERED;
			};
		}
		return AnswerGrader.isCorrect(normalizeAnswer(request.answerText()), meaning) ? ReviewResult.TYPED_CORRECT
				: ReviewResult.TYPED_WRONG;
	}

	private static String normalizeAnswer(String answer) {
		return answer == null ? "" : answer.strip();
	}

	private static SummaryRow summaryRow(SessionItemRow r) {
		if (!r.isAnswered()) {
			return new SummaryRow(r.getItemId(), r.getPosition(), r.getTerm(), null, false, null, null, null, null);
		}
		return new SummaryRow(r.getItemId(), r.getPosition(), r.getTerm(), r.getMeaning(), true, r.getAnswerText(),
				r.getFlashcardRating(), r.getCorrect(), WordStatus.of(r.getBoxAfter() == null ? 0 : r.getBoxAfter()));
	}

}
