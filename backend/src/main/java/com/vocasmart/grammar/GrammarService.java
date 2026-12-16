package com.vocasmart.grammar;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.domain.grammar.GrammarExampleParser;
import com.vocasmart.domain.grammar.GrammarTitleParser;
import com.vocasmart.domain.grammar.ParsedExample;
import com.vocasmart.domain.grammar.ParsedTitle;
import com.vocasmart.domain.importing.ImportValidator;
import com.vocasmart.grammar.dto.GrammarListResponse;
import com.vocasmart.grammar.dto.GrammarRequest;
import com.vocasmart.grammar.dto.GrammarTopicResponse;
import com.vocasmart.user.AppUserRepository;

/**
 * 12 thì hệ thống (chỉ xem) và cấu trúc ngữ pháp cá nhân, cùng trạng thái học riêng của từng người (PRD 4.5).
 */
@Service
public class GrammarService {

	/** Tối đa 200 cấu trúc cá nhân mỗi người (PRD 4.5, kiến trúc mục 11). */
	public static final int MAX_STRUCTURES = 200;

	private final GrammarTopicRepository topics;

	private final GrammarProgressRepository progress;

	private final AppUserRepository users;

	private final Clock clock;

	GrammarService(GrammarTopicRepository topics, GrammarProgressRepository progress, AppUserRepository users,
			Clock clock) {
		this.topics = topics;
		this.progress = progress;
		this.users = users;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public GrammarListResponse list(UUID userId, GrammarKind kind) {
		List<GrammarTopicResponse> items = topics.findVisible(userId, kind.name())
			.stream()
			.map(GrammarService::toResponse)
			.toList();
		GrammarCounts counts = topics.countVisible(userId);
		return new GrammarListResponse(items, new GrammarListResponse.GrammarTabCounts(counts.getTenses(), counts.getStructures()));
	}

	/** Thì hệ thống hoặc cấu trúc của chính người gọi; cấu trúc của người khác ⇒ 404. */
	@Transactional(readOnly = true)
	public GrammarTopicResponse get(UUID userId, UUID topicId) {
		return topics.findVisibleById(topicId, userId).map(GrammarService::toResponse).orElseThrow(ApiException::notFound);
	}

	@Transactional
	public GrammarTopicResponse create(UUID userId, GrammarRequest request) {
		// Khóa dòng tài khoản để hai yêu cầu song song không cùng vượt qua bước đếm (kiến trúc mục 6.3).
		users.lockById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
		if (topics.countByUserId(userId) >= MAX_STRUCTURES) {
			throw ApiException.limitExceeded(MAX_STRUCTURES);
		}
		GrammarTopic saved = topics.saveAndFlush(GrammarTopic.custom(userId, request.title(), request.formula(),
				request.description(), request.example(), request.details(), clock.instant()));
		if (request.status() != null && request.status() != GrammarStatus.NOT_STARTED) {
			progress.upsert(userId, saved.getId(), request.status().name(), clock.instant());
		}
		return get(userId, saved.getId());
	}

	@Transactional
	public GrammarTopicResponse update(UUID userId, UUID topicId, GrammarRequest request) {
		GrammarTopic topic = ownStructure(userId, topicId);
		topic.update(request.title(), request.formula(), request.description(), request.example(), request.details(),
				clock.instant());
		topics.saveAndFlush(topic);
		if (request.status() != null) {
			progress.upsert(userId, topicId, request.status().name(), clock.instant());
		}
		return get(userId, topicId);
	}

	/** Xóa cấu trúc; trạng thái học đi theo ({@code ON DELETE CASCADE}). */
	@Transactional
	public void delete(UUID userId, UUID topicId) {
		topics.delete(ownStructure(userId, topicId));
	}

	@Transactional
	public GrammarTopicResponse updateProgress(UUID userId, UUID topicId, GrammarStatus status) {
		topics.findVisibleById(topicId, userId).orElseThrow(ApiException::notFound);
		progress.upsert(userId, topicId, status.name(), clock.instant());
		return get(userId, topicId);
	}

	/** Cấu trúc cá nhân của một buổi học, đầy đủ bài học chi tiết (PRD 4.12). */
	@Transactional(readOnly = true)
	public List<GrammarTopicResponse> listInLesson(UUID userId, UUID lessonId) {
		return topics.findInLesson(userId, lessonId).stream().map(GrammarService::toResponse).toList();
	}

	/** Thì hệ thống đã học trong buổi (PRD 4.12, quyết định 2 của spec). */
	@Transactional(readOnly = true)
	public List<GrammarTopicResponse> tensesOfLesson(UUID userId, UUID lessonId) {
		return topics.findTensesOfLesson(userId, lessonId).stream().map(GrammarService::toResponse).toList();
	}

	// ------------------------------------------------------------------ nhập bài học (PRD 4.11, Q60)

	/** 12 thì hệ thống theo thứ tự của V2. */
	@Transactional(readOnly = true)
	public List<TenseRef> tenses(UUID userId) {
		return topics.findVisible(userId, GrammarKind.TENSE.name())
			.stream()
			.map(row -> new TenseRef(row.getId(), row.getTitleVi(), row.getTitleEn()))
			.toList();
	}

	/** Khóa so trùng ({@code ImportValidator.key}) của tiêu đề các cấu trúc cá nhân đã có. */
	@Transactional(readOnly = true)
	public Set<String> customTitleKeys(UUID userId) {
		return topics.findByUserId(userId)
			.stream()
			.map(t -> ImportValidator.key(t.getTitleVi()))
			.collect(Collectors.toSet());
	}

	/** Bảo đảm thêm {@code adding} cấu trúc không vượt 200 cấu trúc mỗi người. */
	@Transactional(readOnly = true)
	public void checkCapacity(UUID userId, int adding) {
		if (adding > 0 && topics.countByUserId(userId) + adding > MAX_STRUCTURES) {
			throw ApiException.limitExceeded(MAX_STRUCTURES);
		}
	}

	/** Tạo các cấu trúc mới của lần nhập, gắn buổi học và lần nhập. Trả số cấu trúc đã tạo. */
	@Transactional(propagation = Propagation.MANDATORY)
	public int importRules(UUID userId, List<ImportedRule> rules, UUID lessonId, UUID importBatchId) {
		Instant now = clock.instant();
		int position = 0;
		for (ImportedRule rule : rules) {
			// Lệch 1 micro giây theo thứ tự trong file để buổi học hiện đúng thứ tự (xem WordService.importWords).
			topics.saveAndFlush(GrammarTopic.imported(userId, rule.title(), rule.formula(), rule.description(),
					rule.example(), rule.details(), lessonId, importBatchId, now.plus(position++, ChronoUnit.MICROS)));
		}
		return rules.size();
	}

	/** Gắn các cấu trúc đã có (theo khóa tiêu đề) vào buổi học, nếu chúng chưa thuộc buổi nào. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void attachExisting(UUID userId, Set<String> titleKeys, UUID lessonId) {
		if (titleKeys.isEmpty()) {
			return;
		}
		for (GrammarTopic topic : topics.findByUserId(userId)) {
			if (titleKeys.contains(ImportValidator.key(topic.getTitleVi()))) {
				topic.attachToLesson(lessonId);
				topics.saveAndFlush(topic);
			}
		}
	}

	/** Hoàn tác: xóa các cấu trúc do một lần nhập tạo ra. Trả số cấu trúc đã xóa. */
	@Transactional(propagation = Propagation.MANDATORY)
	public int deleteImported(UUID userId, UUID importBatchId) {
		List<GrammarTopic> created = topics.findByUserIdAndImportBatchId(userId, importBatchId);
		created.forEach(topics::delete);
		return created.size();
	}

	/**
	 * Cấu trúc cá nhân của chính người gọi. Thì hệ thống ⇒ {@code 403 GRAMMAR_READONLY}; không có hoặc của người khác
	 * ⇒ 404.
	 */
	private GrammarTopic ownStructure(UUID userId, UUID topicId) {
		return topics.findByIdAndUserId(topicId, userId).orElseThrow(() -> {
			boolean tense = topics.findVisibleById(topicId, userId)
				.map(row -> GrammarKind.TENSE.name().equals(row.getKind()))
				.orElse(false);
			return tense ? new ApiException(ErrorCode.GRAMMAR_READONLY) : ApiException.notFound();
		});
	}

	static GrammarTopicResponse toResponse(GrammarTopicRow row) {
		GrammarKind kind = GrammarKind.valueOf(row.getKind());
		String title;
		ParsedTitle parsed;
		if (kind == GrammarKind.TENSE) {
			parsed = new ParsedTitle(row.getTitleVi(), row.getTitleEn());
			title = row.getTitleEn() == null ? row.getTitleVi() : row.getTitleVi() + " (" + row.getTitleEn() + ")";
		}
		else {
			title = row.getTitleVi();
			parsed = GrammarTitleParser.parse(title);
		}
		ParsedExample example = GrammarExampleParser.parse(row.getExample());
		return new GrammarTopicResponse(row.getId(), kind, title, parsed.titleVi(), parsed.titleEn(), row.getFormula(),
				row.getDescription(), row.getExample(), example.exampleEn(), example.exampleVi(), row.getDetails(),
				GrammarStatus.valueOf(row.getStatus()));
	}

}
