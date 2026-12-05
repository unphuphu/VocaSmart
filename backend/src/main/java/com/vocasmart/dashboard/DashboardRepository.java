package com.vocasmart.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.vocasmart.vocabulary.Word;

/**
 * Truy vấn số liệu Tổng quan và lịch học (kiến trúc mục 7.6). Chỉ đọc, mọi truy vấn lọc theo {@code user_id}; đếm
 * bằng {@code COUNT ... FILTER}, không N+1. "Đến hạn hôm nay" nghĩa là {@code next_review_at < startOfTomorrow}.
 */
interface DashboardRepository extends Repository<Word, UUID> {

	/** Luôn trả đúng một dòng (hàm gộp không {@code GROUP BY}). */
	@Query(nativeQuery = true, value = """
			select count(w.id) as totalWords,
			       count(w.id) filter (where w.next_review_at < :startOfTomorrow) as dueToday,
			       (select count(*) from category c where c.user_id = :userId) as categoryCount,
			       cast(coalesce((select s.words_reviewed from study_day s where s.user_id = :userId and s.day = :today), 0)
			           as bigint) as reviewedToday
			from word w
			where w.user_id = :userId
			""")
	DashboardTotals totals(@Param("userId") UUID userId, @Param("today") LocalDate today,
			@Param("startOfTomorrow") Instant startOfTomorrow);

	/** Từ đến hạn sớm nhất (cùng thứ tự với phiên Flashcard, kiến trúc mục 7.7). */
	@Query(nativeQuery = true, value = """
			select w.id as wordId, w.term as term, w.part_of_speech as partOfSpeech, w.meaning_text as meaning,
			       w.example as example, w.example_meaning as exampleMeaning,
			       c.id as categoryId, c.name as categoryName
			from word w
			join category c on c.id = w.category_id and c.user_id = w.user_id
			where w.user_id = :userId and w.next_review_at < :startOfTomorrow
			order by w.next_review_at, w.id
			limit 1
			""")
	Optional<SampleCardRow> earliestDue(@Param("userId") UUID userId,
			@Param("startOfTomorrow") Instant startOfTomorrow);

	/** Danh mục nhiều từ cần ôn nhất; hòa thì nhiều từ hơn, rồi theo tên. */
	@Query(nativeQuery = true, value = """
			select c.id as id, c.name as name,
			       count(w.id) as wordCount,
			       count(w.id) filter (where w.next_review_at < :startOfTomorrow) as dueCount
			from category c
			left join word w on w.category_id = c.id and w.user_id = c.user_id
			where c.user_id = :userId
			group by c.id
			order by dueCount desc, wordCount desc, lower(c.name), c.id
			limit :limit
			""")
	List<CategoryDueRow> topDueCategories(@Param("userId") UUID userId,
			@Param("startOfTomorrow") Instant startOfTomorrow, @Param("limit") int limit);

	/** 12 thì hệ thống và cấu trúc của {@code userId}, kèm số thì người này đã học. */
	@Query(nativeQuery = true, value = """
			select count(*) filter (where t.kind = 'TENSE') as tenseCount,
			       count(*) filter (where t.kind = 'CUSTOM') as structureCount,
			       count(*) filter (where t.kind = 'TENSE' and p.status = 'LEARNED') as learnedTenses
			from grammar_topic t
			left join grammar_progress p on p.topic_id = t.id and p.user_id = :userId
			where t.kind = 'TENSE' or t.owner_user_id = :userId
			""")
	GrammarCountsRow grammarCounts(@Param("userId") UUID userId);

	/**
	 * Thì "Đang học": thì {@code REVIEWING} cập nhật gần nhất, nếu không có thì thì {@code NOT_STARTED} đầu tiên theo thứ
	 * tự hiển thị (không có dòng tiến độ ⇒ {@code NOT_STARTED}).
	 */
	@Query(nativeQuery = true, value = """
			select t.id as id, t.title_vi as titleVi, t.title_en as titleEn
			from grammar_topic t
			left join grammar_progress p on p.topic_id = t.id and p.user_id = :userId
			where t.kind = 'TENSE' and coalesce(p.status, 'NOT_STARTED') <> 'LEARNED'
			order by case when p.status = 'REVIEWING' then 0 else 1 end,
			         case when p.status = 'REVIEWING' then p.updated_at end desc nulls last,
			         t.sort_order, t.id
			limit 1
			""")
	Optional<CurrentTenseRow> currentTense(@Param("userId") UUID userId);

	/** Các ngày đã học trong khoảng {@code [from, to]}, tăng dần. */
	@Query(nativeQuery = true, value = """
			select day from study_day where user_id = :userId and day between :from and :to order by day
			""")
	List<LocalDate> studyDays(@Param("userId") UUID userId, @Param("from") LocalDate from,
			@Param("to") LocalDate to);

	interface DashboardTotals {

		long getTotalWords();

		long getDueToday();

		long getCategoryCount();

		long getReviewedToday();

	}

	interface SampleCardRow {

		UUID getWordId();

		String getTerm();

		String getPartOfSpeech();

		String getMeaning();

		String getExample();

		String getExampleMeaning();

		UUID getCategoryId();

		String getCategoryName();

	}

	interface CategoryDueRow {

		UUID getId();

		String getName();

		long getWordCount();

		long getDueCount();

	}

	interface GrammarCountsRow {

		long getTenseCount();

		long getStructureCount();

		long getLearnedTenses();

	}

	interface CurrentTenseRow {

		UUID getId();

		String getTitleVi();

		String getTitleEn();

	}

}
