package com.vocasmart.vocabulary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;
import com.vocasmart.vocabulary.dto.CategoryFilter;
import com.vocasmart.vocabulary.dto.CategoryListResponse;
import com.vocasmart.vocabulary.dto.CategoryOption;
import com.vocasmart.vocabulary.dto.CategoryRequest;
import com.vocasmart.vocabulary.dto.CategorySummary;
import com.vocasmart.vocabulary.dto.DeleteCategoryResponse;

@Service
public class CategoryService {

	/** Tối đa 100 danh mục mỗi người (kiến trúc mục 11). */
	public static final int MAX_CATEGORIES = 100;

	private final CategoryRepository categories;

	private final AppUserRepository users;

	private final UserTimeService userTime;

	private final Clock clock;

	CategoryService(CategoryRepository categories, AppUserRepository users, UserTimeService userTime, Clock clock) {
		this.categories = categories;
		this.users = users;
		this.userTime = userTime;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public CategoryListResponse list(UUID userId, CategoryFilter filter) {
		List<CategorySummary> all = summaries(userId, null);
		long due = all.stream().filter(isDueToday()).count();
		long mastered = all.stream().filter(CategorySummary::mastered).count();
		List<CategorySummary> items = switch (filter) {
			case ALL -> all;
			case DUE_TODAY -> all.stream().filter(isDueToday()).toList();
			case MASTERED -> all.stream().filter(CategorySummary::mastered).toList();
		};
		return new CategoryListResponse(items, new CategoryListResponse.CategoryFilterCounts(all.size(), due, mastered));
	}

	@Transactional(readOnly = true)
	public List<CategoryOption> options(UUID userId) {
		return summaries(userId, null).stream()
			.sorted(Comparator.comparing(CategorySummary::name, String.CASE_INSENSITIVE_ORDER))
			.map(c -> new CategoryOption(c.id(), c.name(), c.wordCount(), c.dueCount()))
			.toList();
	}

	@Transactional(readOnly = true)
	public CategorySummary get(UUID userId, UUID categoryId) {
		return summaries(userId, categoryId).stream().findFirst().orElseThrow(ApiException::notFound);
	}

	@Transactional
	public CategorySummary create(UUID userId, CategoryRequest request) {
		// Khóa dòng tài khoản để hai yêu cầu song song không cùng vượt qua bước đếm (kiến trúc mục 6.3).
		users.lockById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
		if (categories.countByUserId(userId) >= MAX_CATEGORIES) {
			throw ApiException.limitExceeded(MAX_CATEGORIES);
		}
		if (categories.existsByUserIdAndNameIgnoreCase(userId, request.name())) {
			throw new ApiException(ErrorCode.CATEGORY_NAME_DUPLICATED);
		}
		Category saved = saveOrDuplicate(new Category(userId, request.name(), request.description(), clock.instant()));
		return get(userId, saved.getId());
	}

	@Transactional
	public CategorySummary update(UUID userId, UUID categoryId, CategoryRequest request) {
		Category category = categories.findByIdAndUserId(categoryId, userId).orElseThrow(ApiException::notFound);
		if (categories.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, request.name(), categoryId)) {
			throw new ApiException(ErrorCode.CATEGORY_NAME_DUPLICATED);
		}
		category.update(request.name(), request.description(), clock.instant());
		saveOrDuplicate(category);
		return get(userId, categoryId);
	}

	/** Xóa danh mục và mọi từ bên trong ({@code ON DELETE CASCADE}), trả số từ đã xóa (PRD 4.3, Q17). */
	@Transactional
	public DeleteCategoryResponse delete(UUID userId, UUID categoryId) {
		Category category = categories.findByIdAndUserId(categoryId, userId).orElseThrow(ApiException::notFound);
		long words = categories.countWords(categoryId, userId);
		categories.delete(category);
		return new DeleteCategoryResponse(words);
	}

	private Category saveOrDuplicate(Category category) {
		try {
			return categories.saveAndFlush(category);
		}
		catch (DataIntegrityViolationException ex) {
			// Hai yêu cầu trùng tên chạy song song: unique index (user_id, lower(name)) chặn yêu cầu thứ hai.
			throw new ApiException(ErrorCode.CATEGORY_NAME_DUPLICATED);
		}
	}

	private List<CategorySummary> summaries(UUID userId, UUID categoryId) {
		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		Instant startOfToday = userTime.startOfToday(zone);
		Instant startOfTomorrow = userTime.startOfTomorrow(zone);
		return categories.findStats(userId, categoryId, startOfToday, startOfTomorrow)
			.stream()
			.map(CategoryService::toSummary)
			.toList();
	}

	static CategorySummary toSummary(CategoryStats s) {
		int percent = s.getWordCount() == 0 ? 0 : (int) (s.getMasteredCount() * 100 / s.getWordCount());
		boolean mastered = s.getWordCount() > 0 && s.getMasteredCount() == s.getWordCount();
		boolean completedToday = s.getReviewedTodayCount() > 0 && s.getDueCount() == 0;
		return new CategorySummary(s.getId(), s.getName(), s.getDescription(), s.getWordCount(), s.getDueCount(),
				s.getMasteredCount(), percent, mastered, completedToday);
	}

	private static Predicate<CategorySummary> isDueToday() {
		return c -> c.dueCount() > 0;
	}

}
