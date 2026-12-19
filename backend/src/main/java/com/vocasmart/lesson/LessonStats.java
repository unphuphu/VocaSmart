package com.vocasmart.lesson;

import java.util.UUID;

/** Một buổi kèm số liệu ({@link LessonRepository#findStats}). Ngày là chuỗi {@code YYYY-MM-DD} hoặc null. */
interface LessonStats {

	UUID getId();

	int getSessionNumber();

	String getTitle();

	String getStudiedFrom();

	String getStudiedTo();

	String getStatus();

	long getWordCount();

	long getMasteredCount();

	long getDueCount();

	long getGrammarCount();

	long getTenseCount();

	Integer getPracticeBestPercent();

	/** Ngày luyện tập gần nhất theo múi giờ người dùng, {@code YYYY-MM-DD} hoặc null. */
	String getLastPracticedOn();

}
