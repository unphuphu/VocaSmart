package com.vocasmart.shadowing;

import java.time.Clock;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.activity.ActivityService;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.domain.shadowing.LessonScore;
import com.vocasmart.domain.shadowing.SentenceScore;
import com.vocasmart.domain.shadowing.ShadowingScoreAverager;
import com.vocasmart.shadowing.ShadowingSentenceRepository.LessonStats;
import com.vocasmart.shadowing.dto.ShadowingAttemptRequest;
import com.vocasmart.shadowing.dto.ShadowingAttemptRequest.SentenceScoreRequest;
import com.vocasmart.shadowing.dto.ShadowingAttemptResponse;
import com.vocasmart.shadowing.dto.ShadowingLessonListResponse;
import com.vocasmart.shadowing.dto.ShadowingLessonResponse;
import com.vocasmart.shadowing.dto.ShadowingLessonResponse.ShadowingSentenceResponse;
import com.vocasmart.shadowing.dto.ShadowingLessonSummary;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;

/**
 * Bài Shadowing (dữ liệu chung, chỉ đọc) và lượt luyện của từng người (PRD 4.8, kiến trúc mục 5.3, Q34). Nộp một lượt
 * luyện ghi hôm nay là ngày học (PRD 4.10, kiến trúc mục 7.5, Q54) trong cùng transaction.
 */
@Service
public class ShadowingService {

	private static final Comparator<ShadowingLesson> DISPLAY_ORDER = Comparator.comparing(ShadowingLesson::getTopic)
		.thenComparingInt(ShadowingLesson::getSortOrder);

	private final ShadowingLessonRepository lessons;

	private final ShadowingSentenceRepository sentences;

	private final ShadowingAttemptRepository attempts;

	private final Clock clock;

	private final AppUserRepository users;

	private final ActivityService activity;

	ShadowingService(ShadowingLessonRepository lessons, ShadowingSentenceRepository sentences,
			ShadowingAttemptRepository attempts, Clock clock, AppUserRepository users, ActivityService activity) {
		this.lessons = lessons;
		this.sentences = sentences;
		this.attempts = attempts;
		this.clock = clock;
		this.users = users;
		this.activity = activity;
	}

	/** Bài theo chủ đề (hoặc mọi chủ đề) kèm lượt gần nhất của {@code userId}; 3 truy vấn, không phụ thuộc số bài. */
	@Transactional(readOnly = true)
	public ShadowingLessonListResponse list(UUID userId, ShadowingTopic topic) {
		List<ShadowingLesson> found = topic == null ? lessons.findAllByOrderBySortOrder()
				: lessons.findByTopicOrderBySortOrder(topic);
		List<ShadowingLesson> ordered = found.stream().sorted(DISPLAY_ORDER).toList();
		if (ordered.isEmpty()) {
			return new ShadowingLessonListResponse(List.of());
		}
		Map<UUID, LessonStats> stats = sentences
			.statsByLessonIds(ordered.stream().map(ShadowingLesson::getId).toList())
			.stream()
			.collect(Collectors.toMap(LessonStats::getLessonId, Function.identity()));
		Map<UUID, ShadowingAttempt> latest = attempts.findLatestPerLessonByUserId(userId)
			.stream()
			.collect(Collectors.toMap(ShadowingAttempt::getLessonId, Function.identity()));
		return new ShadowingLessonListResponse(ordered.stream().map(lesson -> {
			LessonStats stat = stats.get(lesson.getId());
			ShadowingAttempt last = latest.get(lesson.getId());
			return new ShadowingLessonSummary(lesson.getId(), lesson.getTopic(), lesson.getTitle(),
					lesson.getAccent(), stat == null ? 0 : (int) stat.getSentenceCount(),
					stat == null ? 0 : stat.getDurationMs(), last == null ? null : toResponse(last));
		}).toList());
	}

	@Transactional(readOnly = true)
	public ShadowingLessonResponse get(UUID userId, UUID lessonId) {
		ShadowingLesson lesson = lessons.findById(lessonId).orElseThrow(ApiException::notFound);
		List<ShadowingSentenceResponse> items = sentences.findByLessonIdOrderByPosition(lessonId)
			.stream()
			.map(s -> new ShadowingSentenceResponse(s.getPosition(), s.getTextEn(), s.getTextVi(), s.getDurationMs(),
					s.getAudioUrl()))
			.toList();
		long durationMs = items.stream().mapToLong(ShadowingSentenceResponse::durationMs).sum();
		ShadowingAttemptResponse last = attempts.findFirstByUserIdAndLessonIdOrderByCreatedAtDescIdDesc(userId, lessonId)
			.map(ShadowingService::toResponse)
			.orElse(null);
		return new ShadowingLessonResponse(lesson.getId(), lesson.getTopic(), lesson.getTitle(), lesson.getAccent(),
				items.size(), durationMs, items, last);
	}

	/**
	 * Lưu một lượt luyện: điểm bài = trung bình điểm các câu đã luyện ({@link ShadowingScoreAverager}). Số câu gửi lên
	 * phải từ 1 tới số câu của bài, {@code position} thuộc bài và không trùng; vi phạm ⇒ {@code 400 VALIDATION_ERROR}.
	 */
	@Transactional
	public ShadowingAttemptResponse submit(UUID userId, UUID lessonId, ShadowingAttemptRequest request) {
		lessons.findById(lessonId).orElseThrow(ApiException::notFound);
		Set<Integer> positions = sentences.findByLessonIdOrderByPosition(lessonId)
			.stream()
			.map(ShadowingSentence::getPosition)
			.collect(Collectors.toSet());
		List<SentenceScoreRequest> scores = request.sentences();
		if (scores.size() > positions.size()) {
			throw validation("sentences", "Size");
		}
		Set<Integer> seen = new HashSet<>();
		for (int i = 0; i < scores.size(); i++) {
			Integer position = scores.get(i).position();
			if (!positions.contains(position)) {
				throw validation("sentences[" + i + "].position", "NotInLesson");
			}
			if (!seen.add(position)) {
				throw validation("sentences[" + i + "].position", "Duplicate");
			}
		}
		LessonScore score = ShadowingScoreAverager.average(scores.stream()
			.map(s -> new SentenceScore(s.pronunciationScore(), s.speedScore(), s.totalScore()))
			.toList());
		// Cắt về micro giây như timestamptz, để response của POST khớp giá trị đọc lại sau này.
		ShadowingAttempt saved = attempts.saveAndFlush(new ShadowingAttempt(userId, lessonId, score.pronunciation(),
				score.speed(), score.total(), score.sentencesPracticed(),
				clock.instant().truncatedTo(ChronoUnit.MICROS)));
		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		activity.recordShadowingPracticed(userId, zone);
		return toResponse(saved);
	}

	private static ApiException validation(String field, String code) {
		return new ApiException(ErrorCode.VALIDATION_ERROR, Map.of("errors", Map.of(field, code)));
	}

	private static ShadowingAttemptResponse toResponse(ShadowingAttempt attempt) {
		return new ShadowingAttemptResponse(attempt.getId(), attempt.getLessonId(), attempt.getPronunciationScore(),
				attempt.getSpeedScore(), attempt.getTotalScore(), attempt.getSentencesPracticed(),
				attempt.getCreatedAt());
	}

}
