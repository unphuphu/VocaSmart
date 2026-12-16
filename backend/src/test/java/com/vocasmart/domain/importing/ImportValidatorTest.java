package com.vocasmart.domain.importing;

import static com.vocasmart.domain.importing.ImportFixtures.NOTHING;
import static com.vocasmart.domain.importing.ImportFixtures.TENSES;
import static com.vocasmart.domain.importing.ImportFixtures.file;
import static com.vocasmart.domain.importing.ImportFixtures.rule;
import static com.vocasmart.domain.importing.ImportFixtures.topic;
import static com.vocasmart.domain.importing.ImportFixtures.word;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.vocasmart.domain.importing.ImportPreview.GrammarPreview;
import com.vocasmart.domain.importing.ImportPreview.WordPreview;

/** PRD 4.11, kiến trúc mục 7.8, spec Nhập bài học (bảng *Chuẩn hóa và cảnh báo*). */
class ImportValidatorTest {

	private static ImportPreview validate(RawImport.File file) {
		return ImportValidator.validate(file, ImportOptions.defaults(), NOTHING);
	}

	private static WordPreview onlyWord(ImportPreview preview) {
		return preview.topics().get(0).words().get(0);
	}

	private static List<ImportIssueCode> codes(List<ImportIssue> issues) {
		return issues.stream().map(ImportIssue::code).toList();
	}

	// ------------------------------------------------------------------ cả file

	@Test
	void validFileKeepsSessionDatesAndSource() {
		ImportPreview preview = validate(file(List.of(topic("Máy tính & Internet", word("log in", "PHRASAL_VERB",
				"đăng nhập"))), List.of(), List.of()));

		assertThat(preview.fileValid()).isTrue();
		assertThat(preview.fileIssues()).isEmpty();
		assertThat(preview.session()).isEqualTo(20);
		assertThat(preview.studiedFrom()).isEqualTo(LocalDate.of(2026, 11, 26));
		assertThat(preview.studiedTo()).isEqualTo(LocalDate.of(2026, 11, 27));
		assertThat(preview.source()).isEqualTo("mistral");
		assertThat(onlyWord(preview).status()).isEqualTo(RowStatus.NEW);
		assertThat(preview.importableCount()).isEqualTo(1);
	}

	@Test
	void wrongFormatOrVersionRejectsWholeFile() {
		RawImport.File wrong = new RawImport.File("other", 2, null, 1, null, null, null,
				List.of(topic("A", word("a", null, "a"))), null, null, null, null);

		ImportPreview preview = validate(wrong);

		assertThat(preview.fileValid()).isFalse();
		assertThat(codes(preview.fileIssues())).containsExactly(ImportIssueCode.FORMAT_INVALID,
				ImportIssueCode.VERSION_UNSUPPORTED);
		assertThat(preview.topics()).isEmpty();
	}

	@Test
	void sessionIsRequiredAndInRange() {
		RawImport.File noSession = new RawImport.File("vocasmart-import", 1, null, null, null, null, null,
				List.of(topic("A", word("a", null, "a"))), null, null, null, null);
		RawImport.File tooBig = new RawImport.File("vocasmart-import", 1, null, 366, null, null, null,
				List.of(topic("A", word("a", null, "a"))), null, null, null, null);

		assertThat(codes(validate(noSession).fileIssues())).containsExactly(ImportIssueCode.SESSION_REQUIRED);
		assertThat(codes(validate(tooBig).fileIssues())).containsExactly(ImportIssueCode.SESSION_OUT_OF_RANGE);
	}

	@Test
	void fileWithNothingToImportIsRejected() {
		assertThat(codes(validate(file(List.of(), List.of(), List.of())).fileIssues()))
			.containsExactly(ImportIssueCode.EMPTY_FILE);
	}

	@Test
	void continuationPartWithOnlyGrammarIsAccepted() {
		// Mistral xuất bài dài thành nhiều phần; phần TIẾP có "topics": [].
		ImportPreview preview = validate(file(List.of(), List.of(), List.of(rule("Câu bị động (Passive Voice)"))));
		assertThat(preview.fileValid()).isTrue();
		assertThat(preview.grammar()).hasSize(1);
	}

	@Test
	void limitsOnTopicsWordsAndGrammar() {
		List<RawImport.Topic> five = Collections.nCopies(5, topic("A", word("a", null, "a")));
		List<RawImport.Word> manyWords = new ArrayList<>();
		for (int i = 0; i < 301; i++) {
			manyWords.add(word("w" + i, null, "nghĩa"));
		}
		List<RawImport.Grammar> manyRules = new ArrayList<>();
		for (int i = 0; i < 31; i++) {
			manyRules.add(rule("Cấu trúc " + i + " (Rule " + i + ")"));
		}

		assertThat(codes(validate(file(five, List.of(), List.of())).fileIssues()))
			.containsExactly(ImportIssueCode.TOO_MANY_TOPICS);
		assertThat(codes(validate(file(List.of(new RawImport.Topic("A", null, manyWords)), List.of(), List.of()))
			.fileIssues())).containsExactly(ImportIssueCode.TOO_MANY_WORDS);
		assertThat(codes(validate(file(List.of(), List.of(), manyRules)).fileIssues()))
			.containsExactly(ImportIssueCode.TOO_MANY_GRAMMAR);
	}

	@Test
	void legacyDayCategoryWordsIsReadAsOneTopic() {
		RawImport.File legacy = new RawImport.File("vocasmart-import", 1, "mistral", null, 1, null, null, null,
				new RawImport.Topic("Ngày 01 - Giới thiệu bản thân", "Giới thiệu bản thân", null),
				List.of(word("name", "NOUN", "tên")), null, List.of());

		ImportPreview preview = validate(legacy);

		assertThat(preview.fileValid()).isTrue();
		assertThat(preview.session()).isEqualTo(1);
		assertThat(codes(preview.fileIssues())).containsExactly(ImportIssueCode.LEGACY_FORMAT);
		assertThat(preview.topics()).singleElement().satisfies(t -> {
			assertThat(t.name()).isEqualTo("Ngày 01 - Giới thiệu bản thân");
			assertThat(t.description()).isEqualTo("Giới thiệu bản thân");
			assertThat(t.words()).extracting(WordPreview::term).containsExactly("name");
		});
	}

	@Test
	void invalidDatesAreDroppedWithWarning() {
		RawImport.File badDate = new RawImport.File("vocasmart-import", 1, null, 2, null, "26/11/2026", null,
				List.of(topic("A", word("a", null, "a"))), null, null, null, null);
		RawImport.File reversed = new RawImport.File("vocasmart-import", 1, null, 2, null, "2026-11-27",
				"2026-11-26", List.of(topic("A", word("a", null, "a"))), null, null, null, null);

		ImportPreview bad = validate(badDate);
		assertThat(bad.fileValid()).isTrue();
		assertThat(bad.studiedFrom()).isNull();
		assertThat(codes(bad.fileIssues())).containsExactly(ImportIssueCode.DATE_INVALID);

		ImportPreview rev = validate(reversed);
		assertThat(rev.studiedFrom()).isEqualTo(LocalDate.of(2026, 11, 27));
		assertThat(rev.studiedTo()).isNull();
		assertThat(codes(rev.fileIssues())).containsExactly(ImportIssueCode.DATE_RANGE_INVALID);
	}

	@Test
	void longSourceIsTruncated() {
		RawImport.File longSource = new RawImport.File("vocasmart-import", 1, "m".repeat(40), 2, null, null, null,
				List.of(topic("A", word("a", null, "a"))), null, null, null, null);
		ImportPreview preview = validate(longSource);
		assertThat(preview.source()).hasSize(30);
		assertThat(codes(preview.fileIssues())).containsExactly(ImportIssueCode.SOURCE_TRUNCATED);
	}

	// ------------------------------------------------------------------ thì

	@Test
	void tensesMatchByEnglishOrVietnameseNameIgnoringCase() {
		ImportPreview preview = validate(file(List.of(), List.of("present simple", "Quá khứ đơn",
				"Hiện tại hoàn thành (Present Perfect)", "Present Simple"), List.of()));

		assertThat(preview.tenses()).containsExactly("Present Simple", "Past Simple", "Present Perfect");
		assertThat(preview.fileIssues()).isEmpty();
	}

	@Test
	void unknownTenseIsWarnedAndSkipped() {
		ImportPreview preview = validate(file(List.of(), List.of("Present Simple", "Passive Voice"), List.of()));

		assertThat(preview.tenses()).containsExactly("Present Simple");
		assertThat(preview.fileIssues())
			.containsExactly(ImportIssue.of(ImportIssueCode.TENSE_UNKNOWN, "Passive Voice"));
	}

	// ------------------------------------------------------------------ chủ đề và từ

	@Test
	void topicNameIsRequiredAndLimited() {
		ImportPreview preview = validate(file(List.of(topic(" ", word("a", null, "a")),
				topic("x".repeat(61), word("b", null, "b"))), List.of(), List.of()));

		assertThat(codes(preview.topics().get(0).issues())).containsExactly(ImportIssueCode.TOPIC_NAME_REQUIRED);
		assertThat(codes(preview.topics().get(1).issues())).containsExactly(ImportIssueCode.TOPIC_NAME_TOO_LONG);
		assertThat(preview.topics()).allSatisfy(t -> assertThat(t.words()).allSatisfy(w -> {
			assertThat(w.status()).isEqualTo(RowStatus.ERROR);
			assertThat(codes(w.issues())).contains(ImportIssueCode.TOPIC_INVALID);
		}));
		assertThat(preview.importableCount()).isZero();
	}

	@Test
	void longTopicDescriptionIsDroppedWithWarning() {
		ImportPreview preview = validate(file(List.of(new RawImport.Topic("A", "d".repeat(201),
				List.of(word("a", null, "a")))), List.of(), List.of()));
		assertThat(preview.topics().get(0).description()).isNull();
		assertThat(codes(preview.topics().get(0).issues()))
			.containsExactly(ImportIssueCode.TOPIC_DESCRIPTION_TOO_LONG);
		assertThat(onlyWord(preview).status()).isEqualTo(RowStatus.NEW);
	}

	@Test
	void wordIndexesRunAcrossTopics() {
		ImportPreview preview = validate(file(List.of(topic("A", word("a", null, "a"), word("b", null, "b")),
				topic("B", word("c", null, "c"))), List.of(), List.of()));
		assertThat(preview.topics().get(1).words().get(0).index()).isEqualTo(2);
	}

	@Test
	void requiredWordFieldsMakeRowAnError() {
		ImportPreview preview = validate(file(List.of(topic("A", word(" ", null, "nghĩa"), word("b", null, " "))),
				List.of(), List.of()));
		List<WordPreview> words = preview.topics().get(0).words();

		assertThat(words.get(0).issues()).containsExactly(ImportIssue.of(ImportIssueCode.REQUIRED, "term"));
		assertThat(words.get(1).issues()).containsExactly(ImportIssue.of(ImportIssueCode.REQUIRED, "meaning"));
		assertThat(words).allSatisfy(w -> assertThat(w.status()).isEqualTo(RowStatus.ERROR));
	}

	@Test
	void tooLongFieldsMakeRowAnError() {
		RawImport.Word longTerm = word("t".repeat(81), null, "nghĩa");
		RawImport.Word longMeaning = word("b", null, "n".repeat(201));
		RawImport.Word longExample = new RawImport.Word("c", null, "nghĩa", "e".repeat(301), "v".repeat(301));

		List<WordPreview> words = validate(file(List.of(topic("A", longTerm, longMeaning, longExample)), List.of(),
				List.of()))
			.topics()
			.get(0)
			.words();

		assertThat(words.get(0).issues()).containsExactly(ImportIssue.of(ImportIssueCode.TOO_LONG, "term"));
		assertThat(words.get(1).issues()).containsExactly(ImportIssue.of(ImportIssueCode.TOO_LONG, "meaning"));
		assertThat(words.get(2).issues()).containsExactly(ImportIssue.of(ImportIssueCode.TOO_LONG, "example"),
				ImportIssue.of(ImportIssueCode.TOO_LONG, "exampleMeaning"));
	}

	@Test
	void whitespaceIsCollapsedAndEmptyExampleBecomesNull() {
		RawImport.Word raw = new RawImport.Word("  log   in ", null, " đăng  nhập ", "  ", null);
		WordPreview w = onlyWord(validate(file(List.of(topic("A", raw)), List.of(), List.of())));
		assertThat(w.term()).isEqualTo("log in");
		assertThat(w.meaning()).isEqualTo("đăng nhập");
		assertThat(w.example()).isNull();
		assertThat(w.exampleMeaning()).isNull();
	}

	@Test
	void repeatedMeaningIsMergedSilently() {
		WordPreview w = onlyWord(validate(file(List.of(topic("A", word("online", "ADJECTIVE",
				"trực tuyến, trực tuyến"))), List.of(), List.of())));
		assertThat(w.meaning()).isEqualTo("trực tuyến");
		assertThat(w.status()).isEqualTo(RowStatus.NEW);
	}

	@Test
	void parenthesesAreRemovedByDefaultWithWarning() {
		WordPreview w = onlyWord(validate(file(List.of(topic("A", word("introduce", "VERB",
				"giới thiệu (bản thân ai đó lần đầu)"))), List.of(), List.of())));
		assertThat(w.meaning()).isEqualTo("giới thiệu");
		assertThat(w.status()).isEqualTo(RowStatus.WARNING);
		assertThat(w.issues()).containsExactly(ImportIssue.of(ImportIssueCode.MEANING_PARENTHESES_REMOVED, "meaning"));
	}

	@Test
	void parenthesesAreKeptWhenOptionIsOff() {
		RawImport.File f = file(List.of(topic("A", word("live", "VERB", "sống, ở (tại một nơi)"))), List.of(),
				List.of());
		WordPreview w = onlyWord(ImportValidator.validate(f, new ImportOptions(false), NOTHING));
		assertThat(w.meaning()).isEqualTo("sống, ở (tại một nơi)");
		assertThat(w.issues()).containsExactly(ImportIssue.of(ImportIssueCode.MEANING_HAS_PARENTHESES, "meaning"));
	}

	@Test
	void partOfSpeechFromStudyNotesIsMapped() {
		WordPreview w = onlyWord(validate(file(List.of(topic("A", word("book", "n./v.", "sách, đặt"))), List.of(),
				List.of())));
		assertThat(w.partOfSpeech()).isEqualTo("NOUN");
		assertThat(w.status()).isEqualTo(RowStatus.NEW);
	}

	@Test
	void unknownPartOfSpeechBecomesNullWithWarning() {
		WordPreview w = onlyWord(validate(file(List.of(topic("A", word("book", "danh từ", "sách"))), List.of(),
				List.of())));
		assertThat(w.partOfSpeech()).isNull();
		assertThat(w.status()).isEqualTo(RowStatus.WARNING);
		assertThat(codes(w.issues())).containsExactly(ImportIssueCode.PART_OF_SPEECH_UNKNOWN);
	}

	@Test
	void missingPartOfSpeechIsFine() {
		WordPreview w = onlyWord(validate(file(List.of(topic("A", word("book", null, "sách"))), List.of(),
				List.of())));
		assertThat(w.partOfSpeech()).isNull();
		assertThat(w.issues()).isEmpty();
	}

	@Test
	void sameTermTwiceInTopicIsDuplicateButOtherTopicIsFine() {
		ImportPreview preview = validate(file(List.of(topic("A", word("Mail", null, "thư"), word("mail", null, "thư")),
				topic("B", word("mail", null, "thư"))), List.of(), List.of()));

		assertThat(preview.topics().get(0).words().get(0).status()).isEqualTo(RowStatus.NEW);
		assertThat(preview.topics().get(0).words().get(1).issues())
			.containsExactly(ImportIssue.of(ImportIssueCode.DUPLICATE_IN_FILE, "term"));
		assertThat(preview.topics().get(0).words().get(1).status()).isEqualTo(RowStatus.DUPLICATE);
		assertThat(preview.topics().get(1).words().get(0).status()).isEqualTo(RowStatus.NEW);
	}

	@Test
	void termAlreadyInTargetCategoryIsDuplicate() {
		ExistingContent existing = new ExistingContent(Map.of("máy tính & internet", Set.of("log in")), Set.of(),
				TENSES);
		RawImport.File f = file(List.of(topic("Máy Tính  & Internet", word("Log In", null, "đăng nhập"),
				word("log out", null, "đăng xuất"))), List.of(), List.of());

		List<WordPreview> words = ImportValidator.validate(f, ImportOptions.defaults(), existing)
			.topics()
			.get(0)
			.words();

		assertThat(words.get(0).issues()).containsExactly(ImportIssue.of(ImportIssueCode.DUPLICATE_EXISTING, "term"));
		assertThat(words.get(1).status()).isEqualTo(RowStatus.NEW);
	}

	@Test
	void errorOutranksDuplicateAndWarning() {
		RawImport.Word w = new RawImport.Word("mail", "danh từ", "thư (giấy)", "e".repeat(301), null);
		ImportPreview preview = validate(file(List.of(topic("A", word("mail", null, "thư"), w)), List.of(),
				List.of()));
		assertThat(preview.topics().get(0).words().get(1).status()).isEqualTo(RowStatus.ERROR);
	}

	// ------------------------------------------------------------------ ngữ pháp

	@Test
	void validRuleIsNewAndDetailsAreKeptVerbatim() {
		String details = "## Công thức\n| make + O + V\n\n## Ví dụ\n> She made me rewrite it.\n= Cô ấy bắt tôi viết lại.\n- Sai: made me to → Đúng: made me";
		RawImport.Grammar g = new RawImport.Grammar("Động từ sai khiến (Causative Verbs)", "make + O + V",
				" Mô tả ", "She made me rewrite it.\n(Cô ấy bắt tôi viết lại.)", details);

		GrammarPreview rule = validate(file(List.of(), List.of(), List.of(g))).grammar().get(0);

		assertThat(rule.status()).isEqualTo(RowStatus.NEW);
		assertThat(rule.issues()).isEmpty();
		assertThat(rule.details()).isEqualTo(details);
		assertThat(rule.description()).isEqualTo("Mô tả");
		assertThat(rule.example()).isEqualTo("She made me rewrite it.\n(Cô ấy bắt tôi viết lại.)");
	}

	@Test
	void requiredRuleFieldsMakeRowAnError() {
		RawImport.Grammar g = new RawImport.Grammar(" ", null, "", " ", null);
		GrammarPreview rule = validate(file(List.of(), List.of(), List.of(g))).grammar().get(0);
		assertThat(rule.status()).isEqualTo(RowStatus.ERROR);
		assertThat(rule.issues()).containsExactly(ImportIssue.of(ImportIssueCode.REQUIRED, "title"),
				ImportIssue.of(ImportIssueCode.REQUIRED, "formula"),
				ImportIssue.of(ImportIssueCode.REQUIRED, "description"),
				ImportIssue.of(ImportIssueCode.REQUIRED, "example"));
	}

	@Test
	void tooLongTitleOrFormulaIsAnError() {
		RawImport.Grammar g = new RawImport.Grammar("t".repeat(121), "f".repeat(201), "d", "e", null);
		assertThat(validate(file(List.of(), List.of(), List.of(g))).grammar().get(0).issues()).containsExactly(
				ImportIssue.of(ImportIssueCode.TOO_LONG, "title"), ImportIssue.of(ImportIssueCode.TOO_LONG, "formula"),
				ImportIssue.of(ImportIssueCode.TITLE_MISSING_ENGLISH, "title"));
	}

	@Test
	void titleWithoutEnglishNameIsWarned() {
		GrammarPreview rule = validate(file(List.of(), List.of(), List.of(rule("Vị trí trạng từ")))).grammar().get(0);
		assertThat(rule.status()).isEqualTo(RowStatus.WARNING);
		assertThat(codes(rule.issues())).containsExactly(ImportIssueCode.TITLE_MISSING_ENGLISH);
	}

	@Test
	void parenthesesInsideAFormulaLikeTitleAreNotAnEnglishName() {
		GrammarPreview rule = validate(file(List.of(), List.of(),
				List.of(rule("make/let/help + V nguyên mẫu; ask/tell + someone + (not) to V"))))
			.grammar()
			.get(0);
		assertThat(codes(rule.issues())).containsExactly(ImportIssueCode.TITLE_MISSING_ENGLISH);
	}

	@Test
	void ruleThatIsASystemTenseIsSkippedAndLinked() {
		ImportPreview preview = validate(file(List.of(), List.of(), List.of(rule("Thì hiện tại đơn (Present Simple)"),
				rule("Quá khứ đơn"))));

		assertThat(preview.grammar()).allSatisfy(g -> {
			assertThat(g.status()).isEqualTo(RowStatus.DUPLICATE);
			assertThat(codes(g.issues())).contains(ImportIssueCode.DUPLICATE_SYSTEM_TENSE);
		});
		assertThat(preview.grammar()).extracting(GrammarPreview::matchedTense)
			.containsExactly("Present Simple", "Past Simple");
		assertThat(preview.tenses()).containsExactly("Present Simple", "Past Simple");
	}

	@Test
	void sameRuleTwiceOrAlreadySavedIsDuplicate() {
		ExistingContent existing = new ExistingContent(Map.of(), Set.of("câu bị động (passive voice)"), TENSES);
		RawImport.File f = file(List.of(), List.of(), List.of(rule("Câu bị động (Passive Voice)"),
				rule("So sánh bằng (Equal Comparison)"), rule("so sánh  bằng (Equal Comparison)")));

		List<GrammarPreview> rules = ImportValidator.validate(f, ImportOptions.defaults(), existing).grammar();

		assertThat(rules.get(0).issues()).containsExactly(ImportIssue.of(ImportIssueCode.DUPLICATE_EXISTING, "title"));
		assertThat(rules.get(1).status()).isEqualTo(RowStatus.NEW);
		assertThat(rules.get(2).issues()).containsExactly(ImportIssue.of(ImportIssueCode.DUPLICATE_IN_FILE, "title"));
	}

	@Test
	void detailsWithoutExampleLinesAreWarned() {
		RawImport.Grammar g = new RawImport.Grammar("Vị trí trạng từ (Position of Adverbs)", "f", "d", "e",
				"## Cách dùng\n- Trước động từ thường: She always arrives early.");
		GrammarPreview rule = validate(file(List.of(), List.of(), List.of(g))).grammar().get(0);
		assertThat(codes(rule.issues())).containsExactly(ImportIssueCode.DETAILS_NO_EXAMPLES);
		assertThat(rule.status()).isEqualTo(RowStatus.WARNING);
	}

	@Test
	void exampleLineWithoutMeaningLineIsWarned() {
		RawImport.Grammar g = new RawImport.Grammar("Vị trí trạng từ (Position of Adverbs)", "f", "d", "e",
				"> I have already finished.\n- lưu ý\n> He hasn't answered yet.\n= Anh ấy chưa trả lời.");
		GrammarPreview rule = validate(file(List.of(), List.of(), List.of(g))).grammar().get(0);
		assertThat(codes(rule.issues())).containsExactly(ImportIssueCode.DETAILS_EXAMPLE_WITHOUT_MEANING);
	}

	@Test
	void englishSentenceInsideBulletIsNotWarned() {
		RawImport.Grammar g = new RawImport.Grammar("Động từ sai khiến (Causative Verbs)", "f", "d", "e",
				"> She made me rewrite it.\n= Cô ấy bắt tôi viết lại.\n- Sai: She made me to rewrite → Đúng: She made me rewrite");
		assertThat(validate(file(List.of(), List.of(), List.of(g))).grammar().get(0).issues()).isEmpty();
	}

	@Test
	void blankDetailsBecomeNull() {
		RawImport.Grammar g = new RawImport.Grammar("Động từ sai khiến (Causative Verbs)", "f", "d", "e", "  \n ");
		GrammarPreview rule = validate(file(List.of(), List.of(), List.of(g))).grammar().get(0);
		assertThat(rule.details()).isNull();
		assertThat(rule.issues()).isEmpty();
	}

	@Test
	void importableCountSkipsErrorsAndDuplicates() {
		ImportPreview preview = validate(file(List.of(topic("A", word("a", null, "a"), word("a", null, "a"),
				word("b", "danh từ", "b"), word(" ", null, "c"))), List.of(),
				List.of(rule("Câu bị động (Passive Voice)"), rule("Hiện tại đơn (Present Simple)"))));
		assertThat(preview.importableCount()).isEqualTo(3);
	}

}
