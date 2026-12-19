package com.vocasmart.importing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.domain.importing.ExistingContent;
import com.vocasmart.domain.importing.ImportIssue;
import com.vocasmart.domain.importing.ImportIssueCode;
import com.vocasmart.domain.importing.ImportJson;
import com.vocasmart.domain.importing.ImportOptions;
import com.vocasmart.domain.importing.ImportPreview;
import com.vocasmart.domain.importing.ImportPreview.GrammarPreview;
import com.vocasmart.domain.importing.ImportPreview.TopicPreview;
import com.vocasmart.domain.importing.ImportPreview.WordPreview;
import com.vocasmart.domain.importing.ImportValidator;
import com.vocasmart.domain.importing.RawImport;
import com.vocasmart.domain.importing.RowStatus;
import com.vocasmart.domain.practice.ExerciseValidator;
import com.vocasmart.grammar.GrammarService;
import com.vocasmart.grammar.ImportedRule;
import com.vocasmart.grammar.TenseRef;
import com.vocasmart.importing.dto.ImportBatchResponse;
import com.vocasmart.importing.dto.ImportIssueResponse;
import com.vocasmart.importing.dto.ImportPreviewResponse;
import com.vocasmart.importing.dto.ImportRequest;
import com.vocasmart.importing.dto.ImportResultResponse;
import com.vocasmart.importing.dto.UndoImportResponse;
import com.vocasmart.lesson.Lesson;
import com.vocasmart.lesson.LessonService;
import com.vocasmart.practice.LessonExerciseService;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;
import com.vocasmart.vocabulary.CategoryService;
import com.vocasmart.vocabulary.ImportedWord;
import com.vocasmart.vocabulary.PartOfSpeech;
import com.vocasmart.vocabulary.WordImportResult;
import com.vocasmart.vocabulary.WordService;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Nhập bài học từ file {@code vocasmart-import} v1 (PRD 4.11, kiến trúc mục 5.3a, 7.8, Q60). Parse JSON, nạp dữ liệu
 * đã có, gọi {@link ImportValidator} rồi ghi qua {@code CategoryService}, {@code WordService}, {@code GrammarService},
 * {@code LessonService} để giữ mọi quy tắc sẵn có (trùng từ, hạn mức, lịch ôn, ngày học).
 */
@Service
public class ImportService {

	/** Trường lạ trong file (Mistral thêm) được bỏ qua. */
	private static final JsonMapper JSON = JsonMapper.builder()
		.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
		.build();

	private final ImportBatchRepository batches;

	private final CategoryService categories;

	private final WordService words;

	private final GrammarService grammar;

	private final LessonService lessons;

	private final LessonExerciseService exercises;

	private final AppUserRepository users;

	private final Clock clock;

	ImportService(ImportBatchRepository batches, CategoryService categories, WordService words,
			GrammarService grammar, LessonService lessons, LessonExerciseService exercises, AppUserRepository users,
			Clock clock) {
		this.batches = batches;
		this.categories = categories;
		this.words = words;
		this.grammar = grammar;
		this.lessons = lessons;
		this.exercises = exercises;
		this.users = users;
		this.clock = clock;
	}

	/** Xem trước: kiểm tra và chuẩn hóa, không ghi gì. */
	@Transactional(readOnly = true)
	public ImportPreviewResponse preview(UUID userId, ImportRequest request) {
		Prepared prepared = prepare(userId, request);
		ImportPreview p = prepared.preview();
		if (!p.fileValid()) {
			return new ImportPreviewResponse(false, issues(p.fileIssues()), null, null, null, null, null, false,
					List.of(), List.of(), List.of(), new ImportPreviewResponse.Summary(0, 0, 0, 0, 0, 0, 0, 0));
		}
		Instant alreadyImportedAt = batches
			.findFirstByUserIdAndContentHashOrderByCreatedAtDesc(userId, prepared.contentHash())
			.map(ImportBatch::getCreatedAt)
			.orElse(null);
		List<ImportPreviewResponse.Topic> topics = new ArrayList<>();
		for (TopicPreview topic : p.topics()) {
			Target target = prepared.targets().get(ImportValidator.key(topic.name()));
			topics.add(new ImportPreviewResponse.Topic(topic.name(), topic.description(), issues(topic.issues()),
					target == null ? null : target.categoryId(), target == null ? topic.name() : target.name(),
					topic.words().stream().map(ImportService::toResponse).toList()));
		}
		List<ImportPreviewResponse.Rule> rules = p.grammar().stream().map(ImportService::toResponse).toList();
		return new ImportPreviewResponse(true, issues(p.fileIssues()), p.session(), p.studiedFrom(), p.studiedTo(),
				p.source(), alreadyImportedAt, lessons.exists(userId, p.session()), topics, rules, p.tenses(),
				summary(p, prepared.targets()));
	}

	/** Nhập: kiểm tra lại từ đầu rồi ghi mọi thứ trong một transaction. */
	@Transactional
	public ImportResultResponse commit(UUID userId, ImportRequest request) {
		// Khóa dòng tài khoản để hai lần nhập song song không cùng vượt hạn mức (kiến trúc mục 6.3).
		AppUser user = users.lockById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
		ImportRequest.Options options = request.optionsOrDefault();
		Prepared prepared = prepare(userId, request);
		ImportPreview p = prepared.preview();
		if (!p.fileValid()) {
			throw new ApiException(ErrorCode.IMPORT_INVALID, Map.of("issues", issues(p.fileIssues())));
		}

		// Hạn mức trước khi ghi bất cứ thứ gì: từ mới, danh mục mới, cấu trúc mới.
		Map<String, List<ImportedWord>> wordsByTopic = new LinkedHashMap<>();
		int newWords = 0;
		int skipped = 0;
		for (TopicPreview topic : p.topics()) {
			List<ImportedWord> writable = new ArrayList<>();
			for (WordPreview w : topic.words()) {
				if (writable(w.status()) || hasCode(w.issues(), ImportIssueCode.DUPLICATE_EXISTING)) {
					writable.add(new ImportedWord(w.term(),
							w.partOfSpeech() == null ? null : PartOfSpeech.valueOf(w.partOfSpeech()), w.meaning(),
							w.example(), w.exampleMeaning()));
					newWords += writable(w.status()) ? 1 : 0;
				}
				else {
					skipped++;
				}
			}
			if (!writable.isEmpty()) {
				wordsByTopic.put(ImportValidator.key(topic.name()), writable);
			}
		}
		List<ImportedRule> newRules = new ArrayList<>();
		Set<String> existingRuleKeys = new HashSet<>();
		for (GrammarPreview g : p.grammar()) {
			if (writable(g.status())) {
				newRules.add(new ImportedRule(g.title(), g.formula(), g.description(), g.example(), g.details()));
			}
			else {
				if (hasCode(g.issues(), ImportIssueCode.DUPLICATE_EXISTING)) {
					existingRuleKeys.add(ImportValidator.key(g.title()));
				}
				skipped++;
			}
		}
		long newCategories = wordsByTopic.keySet()
			.stream()
			.filter(key -> prepared.targets().get(key).categoryId() == null)
			.count();
		words.checkCapacity(userId, newWords);
		categories.checkCapacity(userId, (int) newCategories);
		grammar.checkCapacity(userId, newRules.size());

		String title = p.topics()
			.stream()
			.filter(t -> t.issues().stream().noneMatch(i -> i.code().severity() == ImportIssueCode.Severity.ERROR))
			.map(TopicPreview::name)
			.collect(Collectors.joining(" · "));
		Lesson lesson = lessons.upsertForImport(userId, p.session(), title, p.studiedFrom(), p.studiedTo());
		ImportBatch batch = batches
			.saveAndFlush(new ImportBatch(userId, lesson.getId(), p.source(), prepared.contentHash(), clock.instant()));

		WordImportResult wordResult = WordImportResult.none();
		for (TopicPreview topic : p.topics()) {
			String key = ImportValidator.key(topic.name());
			List<ImportedWord> writable = wordsByTopic.get(key);
			if (writable == null) {
				continue;
			}
			Target target = prepared.targets().get(key);
			UUID categoryId = target.categoryId() != null ? target.categoryId()
					: categories.findOrCreateForImport(userId, topic.name(), topic.description());
			wordResult = wordResult.plus(words.importWords(userId, user.zone(), categoryId, writable,
					Boolean.TRUE.equals(options.updateExistingWords()), lesson.getId(), batch.getId()));
		}
		int rulesCreated = grammar.importRules(userId, newRules, lesson.getId(), batch.getId());
		grammar.attachExisting(userId, existingRuleKeys, lesson.getId());
		// Trường mở rộng "exercises" (SPEC-lesson-practice.md): câu lỗi bị bỏ qua, không làm hỏng lần nhập.
		int exercisesCreated = exercises.importExercises(userId, lesson.getId(), batch.getId(),
				ExerciseValidator.validate(rawExercises(prepared.json())));

		Map<String, UUID> tenseIds = grammar.tenses(userId)
			.stream()
			.collect(Collectors.toMap(TenseRef::titleEn, TenseRef::id));
		List<UUID> linked = p.tenses().stream().map(tenseIds::get).filter(id -> id != null).toList();
		lessons.linkTenses(userId, lesson.getId(), linked);

		int totalSkipped = skipped + wordResult.skipped();
		batch.recordCounts(wordResult.created(), wordResult.updated(), rulesCreated, totalSkipped);
		batches.saveAndFlush(batch);
		return new ImportResultResponse(batch.getId(), p.session(), wordResult.created(), wordResult.updated(),
				rulesCreated, totalSkipped, linked.size(), exercisesCreated);
	}

	@Transactional(readOnly = true)
	public ImportBatchResponse.Page history(UUID userId, int page, int size) {
		Page<ImportBatch> result = batches.findByUserIdOrderByCreatedAtDescIdDesc(userId, PageRequest.of(page, size));
		Map<UUID, Integer> sessions = lessons.sessionNumbers(userId, result.getContent()
			.stream()
			.map(ImportBatch::getLessonId)
			.filter(id -> id != null)
			.collect(Collectors.toSet()));
		List<ImportBatchResponse> items = result.getContent()
			.stream()
			.map(b -> new ImportBatchResponse(b.getId(), b.getLessonId() == null ? null : sessions.get(b.getLessonId()),
					b.getSource(), b.getWordsCreated(), b.getWordsUpdated(), b.getGrammarCreated(), b.getSkipped(),
					b.getCreatedAt()))
			.toList();
		return new ImportBatchResponse.Page(items, page, size, result.getTotalElements(), result.getTotalPages());
	}

	/**
	 * Hoàn tác một lần nhập: xóa từ và cấu trúc do nó tạo (từ chỉ được cập nhật thì giữ nguyên), xóa bản ghi lần nhập,
	 * và xóa buổi học nếu buổi không còn mục nào. Lần nhập của người khác ⇒ 404.
	 */
	@Transactional
	public UndoImportResponse undo(UUID userId, UUID importId) {
		ImportBatch batch = batches.findByIdAndUserId(importId, userId).orElseThrow(ApiException::notFound);
		int deletedWords = words.deleteImported(userId, batch.getId());
		int deletedGrammar = grammar.deleteImported(userId, batch.getId());
		UUID lessonId = batch.getLessonId();
		batches.delete(batch);
		boolean lessonDeleted = lessonId != null && lessons.deleteIfEmpty(userId, lessonId);
		return new UndoImportResponse(deletedWords, deletedGrammar, lessonDeleted);
	}

	// ------------------------------------------------------------------ chuẩn bị

	/** Danh mục đích của một chủ đề: có sẵn ({@code categoryId}) hoặc sẽ tạo mới tên {@code name}. */
	private record Target(UUID categoryId, String name) {
	}

	private record Prepared(ImportPreview preview, Map<String, Target> targets, String contentHash, String json) {
	}

	private Prepared prepare(UUID userId, ImportRequest request) {
		ImportRequest.Options options = request.optionsOrDefault();
		ImportOptions validatorOptions = new ImportOptions(!Boolean.FALSE.equals(options.stripMeaningParentheses()));
		Optional<String> json = ImportJson.extract(request.content());
		RawImport.File file = json.flatMap(ImportService::parse).orElse(null);
		if (file == null) {
			return new Prepared(ImportPreview.invalid(List.of(ImportIssue.of(ImportIssueCode.NOT_JSON))), Map.of(),
					"", null);
		}
		String hash = hash(json.get());
		List<ExistingContent.Tense> tenses = grammar.tenses(userId)
			.stream()
			.map(t -> new ExistingContent.Tense(t.titleVi(), t.titleEn()))
			.toList();

		// Lượt 1 chỉ để lấy tên chủ đề đã chuẩn hóa; lượt 2 có dữ liệu đã có để đánh dấu Trùng.
		ImportPreview names = ImportValidator.validate(file, validatorOptions, ExistingContent.empty(tenses));
		if (!names.fileValid()) {
			return new Prepared(names, Map.of(), hash, json.get());
		}
		Map<String, UUID> overrides = new HashMap<>();
		if (options.topicCategories() != null) {
			options.topicCategories().forEach((name, id) -> {
				if (id != null) {
					overrides.put(ImportValidator.key(name), id);
				}
			});
		}
		Map<String, Target> targets = new HashMap<>();
		Map<String, Set<String>> termsByTopic = new HashMap<>();
		for (TopicPreview topic : names.topics()) {
			String key = ImportValidator.key(topic.name());
			if (key.isEmpty() || targets.containsKey(key)) {
				continue;
			}
			UUID chosen = overrides.get(key);
			Target target = chosen != null ? new Target(chosen, categories.ownName(userId, chosen))
					: categories.findIdByName(userId, topic.name())
						.map(id -> new Target(id, topic.name()))
						.orElse(new Target(null, topic.name()));
			targets.put(key, target);
			if (target.categoryId() != null) {
				termsByTopic.put(key, words.termKeys(userId, target.categoryId()));
			}
		}
		ExistingContent existing = new ExistingContent(termsByTopic, grammar.customTitleKeys(userId), tenses);
		return new Prepared(ImportValidator.validate(file, validatorOptions, existing), targets, hash, json.get());
	}

	private static Optional<RawImport.File> parse(String json) {
		try {
			return Optional.ofNullable(JSON.readValue(json, RawImport.File.class));
		}
		catch (JacksonException ex) {
			return Optional.empty();
		}
	}

	/**
	 * Đọc mảng {@code exercises} (nếu có) mà không dùng kiểu cố định: trường sai kiểu thành {@code null} để
	 * {@link ExerciseValidator} bỏ câu đó, thay vì làm hỏng cả file.
	 */
	static List<ExerciseValidator.Raw> rawExercises(String json) {
		JsonNode root;
		try {
			root = json == null ? null : JSON.readTree(json);
		}
		catch (JacksonException ex) {
			return List.of();
		}
		JsonNode list = root == null ? null : root.get("exercises");
		if (list == null || !list.isArray()) {
			return List.of();
		}
		List<ExerciseValidator.Raw> result = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			JsonNode e = list.get(i);
			if (e == null || !e.isObject()) {
				continue;
			}
			List<String> options = null;
			JsonNode o = e.get("options");
			if (o != null && o.isArray()) {
				options = new ArrayList<>();
				for (int j = 0; j < o.size(); j++) {
					options.add(o.get(j).isString() ? o.get(j).asString() : null);
				}
			}
			result.add(new ExerciseValidator.Raw(string(e, "type"), string(e, "skill"), integer(e, "toeicPart"),
					string(e, "question"), string(e, "audioText"), options, integer(e, "answer"),
					string(e, "explanation")));
		}
		return result;
	}

	private static String string(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value != null && value.isString() ? value.asString() : null;
	}

	private static Integer integer(JsonNode node, String field) {
		JsonNode value = node.get(field);
		return value != null && value.isInt() ? value.asInt() : null;
	}

	/** SHA-256 của JSON đã chuẩn hóa (bỏ khoảng trắng thừa), để nhận ra file đã nhập dù định dạng khác. */
	private static String hash(String json) {
		String canonical;
		try {
			JsonNode tree = JSON.readTree(json);
			canonical = JSON.writeValueAsString(tree);
		}
		catch (JacksonException ex) {
			canonical = json;
		}
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	// ------------------------------------------------------------------ chuyển đổi

	private static boolean writable(RowStatus status) {
		return status == RowStatus.NEW || status == RowStatus.WARNING;
	}

	private static boolean hasCode(List<ImportIssue> issues, ImportIssueCode code) {
		return issues.stream().anyMatch(i -> i.code() == code);
	}

	private static List<ImportIssueResponse> issues(List<ImportIssue> issues) {
		return issues.stream().map(ImportIssueResponse::of).toList();
	}

	private static ImportPreviewResponse.Word toResponse(WordPreview w) {
		return new ImportPreviewResponse.Word(w.index(), w.status(), issues(w.issues()), w.term(), w.partOfSpeech(),
				w.meaning(), w.example(), w.exampleMeaning());
	}

	private static ImportPreviewResponse.Rule toResponse(GrammarPreview g) {
		return new ImportPreviewResponse.Rule(g.index(), g.status(), issues(g.issues()), g.title(), g.formula(),
				g.description(), g.example(), g.details(), g.matchedTense());
	}

	private static ImportPreviewResponse.Summary summary(ImportPreview p, Map<String, Target> targets) {
		int words = 0;
		int[] byStatus = new int[RowStatus.values().length];
		Set<String> newCategories = new HashSet<>();
		for (TopicPreview topic : p.topics()) {
			for (WordPreview w : topic.words()) {
				words++;
				byStatus[w.status().ordinal()]++;
				Target target = targets.get(ImportValidator.key(topic.name()));
				if (writable(w.status()) && target != null && target.categoryId() == null) {
					newCategories.add(ImportValidator.key(topic.name()));
				}
			}
		}
		for (GrammarPreview g : p.grammar()) {
			byStatus[g.status().ordinal()]++;
		}
		return new ImportPreviewResponse.Summary(words, p.grammar().size(), byStatus[RowStatus.NEW.ordinal()],
				byStatus[RowStatus.WARNING.ordinal()], byStatus[RowStatus.DUPLICATE.ordinal()],
				byStatus[RowStatus.ERROR.ordinal()], p.importableCount(), newCategories.size());
	}

}
