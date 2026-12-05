package com.vocasmart.vocabulary;

import java.util.UUID;

/** Kết quả {@link CategoryRepository#findStats}. */
interface CategoryStats {

	UUID getId();

	String getName();

	String getDescription();

	long getWordCount();

	long getDueCount();

	long getMasteredCount();

	long getReviewedTodayCount();

}
