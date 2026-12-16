package com.vocasmart.vocabulary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.activity.ActivityService;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.domain.importing.ImportValidator;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;
import com.vocasmart.vocabulary.Word.WordContent;
import com.vocasmart.vocabulary.dto.WordPage;
import com.vocasmart.vocabulary.dto.WordRequest;
import com.vocasmart.vocabulary.dto.WordResponse;

@Service
public class WordService {

	/** Tối đa 5.000 từ mỗi người (kiến trúc mục 11). */
	public static final int MAX_WORDS = 5_000;

	private final WordRepository words;

	private final CategoryRepository categories;

	private final AppUserRepository users;

	private final ActivityService activity;

	private final UserTimeService userTime;

	private final Clock clock;

	WordService(WordRepository words, CategoryRepository categories, AppUserRepository users, ActivityService activity,
			UserTimeService userTime, Clock clock) {
		this.words = words;
		this.categories = categories;
		this.users = users;
		this.activity = activity;
		this.userTime = userTime;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public WordPage listInCategory(UUID userId, UUID categoryId, String query, int page, int size) {
		Category category = ownCategory(userId, categoryId);
		Page<Word> result = words.findInCategory(userId, categoryId, likePattern(query), PageRequest.of(page, size));
		Instant startOfTomorrow = startOfTomorrow(userId);
		List<WordResponse> items = result.getContent()
			.stream()
			.map(word -> toResponse(word, category.getName(), startOfTomorrow))
			.toList();
		return new WordPage(items, page, size, result.getTotalElements(), result.getTotalPages());
	}

	@Transactional(readOnly = true)
	public List<WordResponse> recent(UUID userId, int limit) {
		List<Word> recent = words.findRecent(userId, limit);
		Map<UUID, String> names = categories
			.findByUserIdAndIdIn(userId, recent.stream().map(Word::getCategoryId).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(Category::getId, Category::getName));
		Instant startOfTomorrow = startOfTomorrow(userId);
		return recent.stream()
			.map(word -> toResponse(word, names.get(word.getCategoryId()), startOfTomorrow))
			.toList();
	}

	@Transactional(readOnly = true)
	public WordResponse get(UUID userId, UUID wordId) {
		Word word = words.findByIdAndUserId(wordId, userId).orElseThrow(ApiException::notFound);
		return toResponse(word, ownCategory(userId, word.getCategoryId()).getName(), startOfTomorrow(userId));
	}

	/** Thêm từ và ghi ngày học trong cùng transaction (kiến trúc mục 7.5). */
	@Transactional
	public WordResponse create(UUID userId, WordRequest request) {
		// Khóa dòng tài khoản để hai yêu cầu song song không cùng vượt qua bước đếm (kiến trúc mục 6.3).
		AppUser user = users.lockById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
		if (words.countByUserId(userId) >= MAX_WORDS) {
			throw ApiException.limitExceeded(MAX_WORDS);
		}
		Category category = ownCategory(userId, request.categoryId());
		if (words.existsByUserIdAndCategoryIdAndTermIgnoreCase(userId, category.getId(), request.term())) {
			throw new ApiException(ErrorCode.WORD_DUPLICATED);
		}
		Word word = saveOrDuplicate(new Word(userId, content(request), clock.instant()));
		activity.recordWordAdded(userId, user.zone());
		return toResponse(word, category.getName(), userTime.startOfTomorrow(user.zone()));
	}

	/** Sửa nội dung, có thể chuyển danh mục; không đổi lịch ôn. */
	@Transactional
	public WordResponse update(UUID userId, UUID wordId, WordRequest request) {
		Word word = words.findByIdAndUserId(wordId, userId).orElseThrow(ApiException::notFound);
		Category category = ownCategory(userId, request.categoryId());
		if (words.existsByUserIdAndCategoryIdAndTermIgnoreCaseAndIdNot(userId, category.getId(), request.term(),
				wordId)) {
			throw new ApiException(ErrorCode.WORD_DUPLICATED);
		}
		word.update(content(request), clock.instant());
		saveOrDuplicate(word);
		return toResponse(word, category.getName(), startOfTomorrow(userId));
	}

	@Transactional
	public void delete(UUID userId, UUID wordId) {
		words.delete(words.findByIdAndUserId(wordId, userId).orElseThrow(ApiException::notFound));
	}

	/** Mọi từ của một buổi học, theo thứ tự đã nhập, kèm tên danh mục (PRD 4.12). */
	@Transactional(readOnly = true)
	public List<WordResponse> listInLesson(UUID userId, UUID lessonId) {
		List<Word> inLesson = words.findByUserIdAndLessonIdOrderByCreatedAtAscIdAsc(userId, lessonId);
		Map<UUID, String> names = categories
			.findByUserIdAndIdIn(userId, inLesson.stream().map(Word::getCategoryId).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(Category::getId, Category::getName));
		Instant startOfTomorrow = startOfTomorrow(userId);
		return inLesson.stream().map(word -> toResponse(word, names.get(word.getCategoryId()), startOfTomorrow)).toList();
	}

	// ------------------------------------------------------------------ nhập bài học (PRD 4.11, Q60)

	/** Khóa so trùng ({@code ImportValidator.key}) của các từ đã có trong danh mục. */
	@Transactional(readOnly = true)
	public Set<String> termKeys(UUID userId, UUID categoryId) {
		return words.findByUserIdAndCategoryId(userId, categoryId)
			.stream()
			.map(w -> ImportValidator.key(w.getTerm()))
			.collect(Collectors.toSet());
	}

	/** Bảo đảm thêm {@code adding} từ không vượt 5.000 từ mỗi người (kiến trúc mục 11). */
	@Transactional(readOnly = true)
	public void checkCapacity(UUID userId, int adding) {
		if (words.countByUserId(userId) + adding > MAX_WORDS) {
			throw ApiException.limitExceeded(MAX_WORDS);
		}
	}

	/**
	 * Ghi các từ của một chủ đề vào danh mục, trong transaction của lần nhập. Từ chưa có ⇒ tạo mới (hộp 0, đến hạn
	 * ngay), gắn buổi học và lần nhập, tính vào ngày học. Từ đã có (so không phân biệt hoa thường) ⇒ cập nhật nghĩa và
	 * ví dụ nếu {@code updateExisting}, ngược lại bỏ qua; cả hai trường hợp đều gắn từ vào buổi học nếu từ chưa thuộc
	 * buổi nào, và không đổi lịch ôn. Người gọi đã khóa dòng tài khoản và kiểm tra hạn mức.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public WordImportResult importWords(UUID userId, ZoneId zone, UUID categoryId, List<ImportedWord> imported,
			boolean updateExisting, UUID lessonId, UUID importBatchId) {
		ownCategory(userId, categoryId);
		Map<String, Word> existing = new HashMap<>();
		for (Word word : words.findByUserIdAndCategoryId(userId, categoryId)) {
			existing.put(ImportValidator.key(word.getTerm()), word);
		}
		Instant now = clock.instant();
		// Mỗi từ mới lệch 1 micro giây theo thứ tự trong file, để buổi học và "Vừa thêm gần đây" giữ đúng thứ tự nhập
		// (created_at cùng giá trị thì thứ tự theo id ngẫu nhiên).
		int position = 0;
		int created = 0;
		int updated = 0;
		int skipped = 0;
		for (ImportedWord item : imported) {
			String key = ImportValidator.key(item.term());
			WordContent content = new WordContent(categoryId, item.term(), item.partOfSpeech(), item.meaning(),
					item.example(), item.exampleMeaning());
			Word word = existing.get(key);
			if (word == null) {
				word = words.saveAndFlush(
						Word.imported(userId, content, lessonId, importBatchId, now.plus(position++, ChronoUnit.MICROS)));
				existing.put(key, word);
				activity.recordWordAdded(userId, zone);
				created++;
				continue;
			}
			if (updateExisting) {
				word.update(content, now);
				updated++;
			}
			else {
				skipped++;
			}
			word.attachToLesson(lessonId);
			words.saveAndFlush(word);
		}
		return new WordImportResult(created, updated, skipped);
	}

	/** Hoàn tác: xóa các từ do một lần nhập tạo ra (từ chỉ được cập nhật thì giữ nguyên). Trả số từ đã xóa. */
	@Transactional(propagation = Propagation.MANDATORY)
	public int deleteImported(UUID userId, UUID importBatchId) {
		List<Word> created = words.findByUserIdAndImportBatchId(userId, importBatchId);
		created.forEach(words::delete);
		return created.size();
	}

	/** Danh mục của người khác hoặc không tồn tại ⇒ 404, không tiết lộ nó có tồn tại hay không. */
	private Category ownCategory(UUID userId, UUID categoryId) {
		return categories.findByIdAndUserId(categoryId, userId).orElseThrow(ApiException::notFound);
	}

	private Word saveOrDuplicate(Word word) {
		try {
			return words.saveAndFlush(word);
		}
		catch (DataIntegrityViolationException ex) {
			// Hai yêu cầu trùng từ chạy song song: unique index (category_id, lower(term)) chặn yêu cầu thứ hai.
			throw new ApiException(ErrorCode.WORD_DUPLICATED);
		}
	}

	private Instant startOfTomorrow(UUID userId) {
		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		return userTime.startOfTomorrow(zone);
	}

	private static WordContent content(WordRequest r) {
		return new WordContent(r.categoryId(), r.term(), r.partOfSpeech(), r.meaning(), r.example(),
				r.exampleMeaning());
	}

	/** {@code q} rỗng ⇒ không lọc; ngược lại khớp một phần, thoát ký tự đặc biệt của LIKE. */
	static String likePattern(String query) {
		if (query == null || query.isBlank()) {
			return null;
		}
		String escaped = query.strip()
			.toLowerCase(Locale.ROOT)
			.replace("\\", "\\\\")
			.replace("%", "\\%")
			.replace("_", "\\_");
		return "%" + escaped + "%";
	}

	static WordResponse toResponse(Word w, String categoryName, Instant startOfTomorrow) {
		return new WordResponse(w.getId(), w.getCategoryId(), categoryName, w.getTerm(), w.getPartOfSpeech(),
				w.getMeaning(), w.getExample(), w.getExampleMeaning(), w.getBox(), w.getBox() >= 3,
				w.getNextReviewAt().isBefore(startOfTomorrow), w.getNextReviewAt(), w.getLastReviewedAt(),
				w.getCreatedAt());
	}

}
