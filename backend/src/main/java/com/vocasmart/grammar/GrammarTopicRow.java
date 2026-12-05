package com.vocasmart.grammar;

import java.util.UUID;

/** Một thì/cấu trúc kèm trạng thái học của người gọi ({@link GrammarTopicRepository#findVisible}). */
interface GrammarTopicRow {

	UUID getId();

	String getKind();

	String getTitleVi();

	String getTitleEn();

	String getFormula();

	String getDescription();

	String getExample();

	String getStatus();

}
