package com.vocasmart.review;

import java.util.UUID;

/** Một item của phiên kèm nội dung từ (projection của {@link ReviewSessionRepository#findItemRows}). */
public interface SessionItemRow {

	UUID getItemId();

	UUID getWordId();

	Integer getPosition();

	String getAnswerText();

	String getFlashcardRating();

	Boolean getCorrect();

	Integer getBoxAfter();

	String getTerm();

	String getPartOfSpeech();

	String getMeaning();

	String getExample();

	String getExampleMeaning();

	String getCategoryName();

	default boolean isAnswered() {
		return getCorrect() != null;
	}

}
