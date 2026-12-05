package com.vocasmart.activity;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

interface StudyDayRepository extends Repository<StudyDay, StudyDay.Key> {

	@Modifying
	@Query(nativeQuery = true, value = """
			insert into study_day (user_id, day, words_added) values (:userId, :day, 1)
			on conflict (user_id, day) do update set words_added = study_day.words_added + 1
			""")
	void incrementWordsAdded(@Param("userId") UUID userId, @Param("day") LocalDate day);

	@Modifying
	@Query(nativeQuery = true, value = """
			insert into study_day (user_id, day, words_reviewed) values (:userId, :day, 1)
			on conflict (user_id, day) do update set words_reviewed = study_day.words_reviewed + 1
			""")
	void incrementWordsReviewed(@Param("userId") UUID userId, @Param("day") LocalDate day);

}
