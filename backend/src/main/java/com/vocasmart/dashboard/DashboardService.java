package com.vocasmart.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.time.UserTimeService;
import com.vocasmart.dashboard.DashboardRepository.CategoryDueRow;
import com.vocasmart.dashboard.DashboardRepository.DashboardTotals;
import com.vocasmart.dashboard.DashboardRepository.GrammarCountsRow;
import com.vocasmart.dashboard.dto.CalendarResponse;
import com.vocasmart.dashboard.dto.DashboardCategory;
import com.vocasmart.dashboard.dto.DashboardResponse;
import com.vocasmart.dashboard.dto.GrammarSummary;
import com.vocasmart.dashboard.dto.SampleCard;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;
import com.vocasmart.vocabulary.PartOfSpeech;

/** Số liệu Tổng quan và lịch học tháng (kiến trúc mục 7.6, PRD 4.2). "Hôm nay" theo múi giờ người dùng. */
@Service
public class DashboardService {

	/** Số danh mục hiện trên Tổng quan. */
	static final int TOP_CATEGORIES = 3;

	private final DashboardRepository dashboard;

	private final AppUserRepository users;

	private final UserTimeService userTime;

	DashboardService(DashboardRepository dashboard, AppUserRepository users, UserTimeService userTime) {
		this.dashboard = dashboard;
		this.users = users;
		this.userTime = userTime;
	}

	@Transactional(readOnly = true)
	public DashboardResponse overview(UUID userId) {
		AppUser user = user(userId);
		ZoneId zone = user.zone();
		LocalDate today = userTime.today(zone);
		Instant startOfTomorrow = userTime.startOfDay(today.plusDays(1), zone);

		DashboardTotals totals = dashboard.totals(userId, today, startOfTomorrow);
		SampleCard sample = dashboard.earliestDue(userId, startOfTomorrow)
			.map(row -> new SampleCard(row.getWordId(), row.getTerm(),
					row.getPartOfSpeech() == null ? null : PartOfSpeech.valueOf(row.getPartOfSpeech()),
					row.getMeaning(), row.getExample(), row.getExampleMeaning(), row.getCategoryId(),
					row.getCategoryName()))
			.orElse(null);
		List<DashboardCategory> categories = dashboard.topDueCategories(userId, startOfTomorrow, TOP_CATEGORIES)
			.stream()
			.map(DashboardService::toCategory)
			.toList();
		GrammarCountsRow grammar = dashboard.grammarCounts(userId);
		GrammarSummary.CurrentTense current = dashboard.currentTense(userId)
			.map(row -> new GrammarSummary.CurrentTense(row.getId(), row.getTitleVi(), row.getTitleEn()))
			.orElse(null);

		return new DashboardResponse(user.getDisplayName(), today, totals.getDueToday(), totals.getReviewedToday(),
				user.getDailyGoal(), totals.getTotalWords(), totals.getCategoryCount(), sample, categories,
				new GrammarSummary(grammar.getTenseCount(), grammar.getStructureCount(), grammar.getLearnedTenses(),
						current));
	}

	/** {@code month} null ⇒ tháng hiện tại theo múi giờ người dùng. */
	@Transactional(readOnly = true)
	public CalendarResponse calendar(UUID userId, YearMonth month) {
		LocalDate today = userTime.today(user(userId).zone());
		YearMonth target = month == null ? YearMonth.from(today) : month;
		List<LocalDate> days = dashboard.studyDays(userId, target.atDay(1), target.atEndOfMonth());
		return new CalendarResponse(target.toString(), today, days, days.size(), target.lengthOfMonth());
	}

	private AppUser user(UUID userId) {
		return users.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
	}

	private static DashboardCategory toCategory(CategoryDueRow row) {
		return new DashboardCategory(row.getId(), row.getName(), row.getDueCount(), row.getWordCount());
	}

}
