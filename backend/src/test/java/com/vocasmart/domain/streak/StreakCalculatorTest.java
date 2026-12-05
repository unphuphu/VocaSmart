package com.vocasmart.domain.streak;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.SortedSet;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Kiến trúc mục 7.3, PRD 4.10. */
class StreakCalculatorTest {

	private static final LocalDate TODAY = LocalDate.parse("2026-12-05");

	@Test
	void noStudyDaysGivesZero() {
		assertThat(StreakCalculator.currentStreak(new TreeSet<>(), TODAY)).isZero();
	}

	@Test
	void studiedOnlyTodayGivesOne() {
		assertThat(StreakCalculator.currentStreak(days(0), TODAY)).isEqualTo(1);
	}

	@Test
	void studiedOnlyYesterdayStillCountsUntilTodayEnds() {
		assertThat(StreakCalculator.currentStreak(days(1), TODAY)).isEqualTo(1);
	}

	@Test
	void lastStudyTwoDaysAgoBreaksTheStreak() {
		assertThat(StreakCalculator.currentStreak(days(2, 3, 4), TODAY)).isZero();
	}

	@ParameterizedTest(name = "[{index}] cách hôm nay {0} ngày ⇒ streak {1}")
	@CsvSource(delimiter = ';', textBlock = """
			0,1,2,3,4;       5
			1,2,3;           3
			0,1,3,4,5;       2
			1,2,4,5,6,7;     2
			0,2,3,4;         1
			""")
	void countsConsecutiveDaysBackFromTodayOrYesterday(String offsets, int expected) {
		int[] values = Arrays.stream(offsets.split(",")).map(String::trim).mapToInt(Integer::parseInt).toArray();

		assertThat(StreakCalculator.currentStreak(days(values), TODAY)).isEqualTo(expected);
	}

	@Test
	void todayAndYesterdayBothStudiedCountFromToday() {
		assertThat(StreakCalculator.currentStreak(days(0, 1), TODAY)).isEqualTo(2);
	}

	@Test
	void daysAfterTodayAreIgnored() {
		SortedSet<LocalDate> studyDays = days(0, 1);
		studyDays.add(TODAY.plusDays(1));

		assertThat(StreakCalculator.currentStreak(studyDays, TODAY)).isEqualTo(2);
	}

	@Test
	void longStreakAcrossMonthAndYearBoundary() {
		SortedSet<LocalDate> studyDays = new TreeSet<>();
		for (int i = 0; i < 400; i++) {
			studyDays.add(TODAY.minusDays(i));
		}

		assertThat(StreakCalculator.currentStreak(studyDays, TODAY)).isEqualTo(400);
	}

	/** Ngày học cách {@link #TODAY} các số ngày cho trước. */
	private static SortedSet<LocalDate> days(int... offsets) {
		SortedSet<LocalDate> result = new TreeSet<>();
		for (int offset : offsets) {
			result.add(TODAY.minusDays(offset));
		}
		return result;
	}

}
