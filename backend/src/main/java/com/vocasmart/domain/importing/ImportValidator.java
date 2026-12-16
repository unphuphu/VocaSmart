package com.vocasmart.domain.importing;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import com.vocasmart.domain.grammar.GrammarTitleParser;
import com.vocasmart.domain.grammar.ParsedTitle;
import com.vocasmart.domain.importing.ImportIssueCode.Severity;
import com.vocasmart.domain.importing.ImportPreview.GrammarPreview;
import com.vocasmart.domain.importing.ImportPreview.TopicPreview;
import com.vocasmart.domain.importing.ImportPreview.WordPreview;

/**
 * Kiểm tra và chuẩn hóa file {@code vocasmart-import} v1 (PRD 4.11, kiến trúc mục 7.8, spec Nhập bài học). Hàm thuần,
 * chỉ dùng JDK: không đọc DB, không parse JSON. Service parse JSON thành {@link RawImport.File}, nạp
 * {@link ExistingContent} rồi gọi {@link #validate}.
 */
public final class ImportValidator {

	public static final String FORMAT = "vocasmart-import";

	public static final int VERSION = 1;

	public static final int SESSION_MIN = 1;

	public static final int SESSION_MAX = 365;

	public static final int MAX_TOPICS = 4;

	public static final int MAX_WORDS = 300;

	public static final int MAX_GRAMMAR = 30;

	static final int SOURCE_MAX = 30;

	static final int TOPIC_NAME_MAX = 60;

	static final int TOPIC_DESCRIPTION_MAX = 200;

	static final int TERM_MAX = 80;

	static final int MEANING_MAX = 200;

	static final int EXAMPLE_MAX = 300;

	static final int TITLE_MAX = 120;

	static final int FORMULA_MAX = 200;

	private static final Pattern WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

	private ImportValidator() {
	}

	/** Gộp mọi khoảng trắng thành một dấu cách và cắt hai đầu; {@code null} ⇒ "". */
	static String collapse(String s) {
		return s == null ? "" : WHITESPACE.matcher(s).replaceAll(" ").strip();
	}

	/** Khóa so trùng: gộp khoảng trắng, chữ thường. Service dùng cùng hàm này khi nạp {@link ExistingContent}. */
	public static String key(String s) {
		return collapse(s).toLowerCase(Locale.ROOT);
	}

	public static ImportPreview validate(RawImport.File file, ImportOptions options, ExistingContent existing) {
		if (file == null) {
			return ImportPreview.invalid(List.of(ImportIssue.of(ImportIssueCode.NOT_JSON)));
		}
		List<ImportIssue> fileIssues = new ArrayList<>();
		if (!FORMAT.equals(collapse(file.format()))) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.FORMAT_INVALID, "format"));
		}
		if (file.version() == null || file.version() != VERSION) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.VERSION_UNSUPPORTED, "version"));
		}
		Integer session = file.session() != null ? file.session() : file.day();
		if (session == null) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.SESSION_REQUIRED, "session"));
		}
		else if (session < SESSION_MIN || session > SESSION_MAX) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.SESSION_OUT_OF_RANGE, "session"));
		}

		List<RawImport.Topic> rawTopics = topicsOf(file, fileIssues);
		List<RawImport.Grammar> rawGrammar = file.grammar() == null ? List.of() : file.grammar();
		List<String> rawTenses = file.tenses() == null ? List.of() : file.tenses();
		int wordCount = rawTopics.stream().mapToInt(t -> t.words() == null ? 0 : t.words().size()).sum();
		if (rawTopics.isEmpty() && rawGrammar.isEmpty() && rawTenses.isEmpty()) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.EMPTY_FILE));
		}
		if (rawTopics.size() > MAX_TOPICS) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.TOO_MANY_TOPICS, "topics"));
		}
		if (wordCount > MAX_WORDS) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.TOO_MANY_WORDS, "words"));
		}
		if (rawGrammar.size() > MAX_GRAMMAR) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.TOO_MANY_GRAMMAR, "grammar"));
		}
		if (fileIssues.stream().anyMatch(i -> i.code().severity() == Severity.FILE_ERROR)) {
			return ImportPreview.invalid(fileIssues);
		}

		String source = collapse(file.source());
		if (source.length() > SOURCE_MAX) {
			source = source.substring(0, SOURCE_MAX);
			fileIssues.add(ImportIssue.of(ImportIssueCode.SOURCE_TRUNCATED, "source"));
		}
		LocalDate from = date(file.studiedFrom(), "studiedFrom", fileIssues);
		LocalDate to = date(file.studiedTo(), "studiedTo", fileIssues);
		if (from != null && to != null && to.isBefore(from)) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.DATE_RANGE_INVALID, "studiedTo"));
			to = null;
		}

		TenseIndex tenseIndex = new TenseIndex(existing.tenses());
		Set<String> tenses = new LinkedHashSet<>();
		for (String name : rawTenses) {
			Optional<String> tense = tenseIndex.find(name);
			if (tense.isPresent()) {
				tenses.add(tense.get());
			}
			else if (!collapse(name).isEmpty()) {
				fileIssues.add(ImportIssue.of(ImportIssueCode.TENSE_UNKNOWN, collapse(name)));
			}
		}

		List<TopicPreview> topics = new ArrayList<>();
		int index = 0;
		for (RawImport.Topic raw : rawTopics) {
			TopicPreview topic = topic(raw, index, options, existing);
			topics.add(topic);
			index += topic.words().size();
		}
		List<GrammarPreview> grammar = grammar(rawGrammar, existing, tenseIndex, tenses);

		return new ImportPreview(true, List.copyOf(fileIssues), session, from, to, source.isEmpty() ? null : source,
				List.copyOf(topics), grammar, List.copyOf(tenses));
	}

	/** Dạng mới ({@code topics}) hoặc dạng thử đầu tiên ({@code category} + {@code words}, cảnh báo). */
	private static List<RawImport.Topic> topicsOf(RawImport.File file, List<ImportIssue> fileIssues) {
		if (file.topics() != null) {
			return file.topics().stream().filter(t -> t != null).toList();
		}
		if (file.category() != null || file.words() != null) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.LEGACY_FORMAT, "topics"));
			RawImport.Topic category = file.category();
			return List.of(new RawImport.Topic(category == null ? null : category.name(),
					category == null ? null : category.description(), file.words()));
		}
		return List.of();
	}

	private static LocalDate date(String raw, String field, List<ImportIssue> fileIssues) {
		String text = collapse(raw);
		if (text.isEmpty()) {
			return null;
		}
		try {
			return LocalDate.parse(text);
		}
		catch (DateTimeParseException ex) {
			fileIssues.add(ImportIssue.of(ImportIssueCode.DATE_INVALID, field));
			return null;
		}
	}

	// ------------------------------------------------------------------ từ vựng

	private static TopicPreview topic(RawImport.Topic raw, int firstIndex, ImportOptions options,
			ExistingContent existing) {
		List<ImportIssue> topicIssues = new ArrayList<>();
		String name = collapse(raw.name());
		if (name.isEmpty()) {
			topicIssues.add(ImportIssue.of(ImportIssueCode.TOPIC_NAME_REQUIRED, "name"));
		}
		else if (name.length() > TOPIC_NAME_MAX) {
			topicIssues.add(ImportIssue.of(ImportIssueCode.TOPIC_NAME_TOO_LONG, "name"));
		}
		String description = collapse(raw.description());
		if (description.length() > TOPIC_DESCRIPTION_MAX) {
			topicIssues.add(ImportIssue.of(ImportIssueCode.TOPIC_DESCRIPTION_TOO_LONG, "description"));
			description = "";
		}
		boolean topicInvalid = topicIssues.stream().anyMatch(i -> i.code().severity() == Severity.ERROR);
		String topicKey = key(name);

		List<WordPreview> words = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		List<RawImport.Word> rawWords = raw.words() == null ? List.of() : raw.words();
		for (int i = 0; i < rawWords.size(); i++) {
			RawImport.Word w = rawWords.get(i) == null ? new RawImport.Word(null, null, null, null, null)
					: rawWords.get(i);
			words.add(word(w, firstIndex + i, options, topicInvalid, topicKey, seen, existing));
		}
		return new TopicPreview(name, description.isEmpty() ? null : description, List.copyOf(topicIssues),
				List.copyOf(words));
	}

	private static WordPreview word(RawImport.Word raw, int index, ImportOptions options, boolean topicInvalid,
			String topicKey, Set<String> seen, ExistingContent existing) {
		List<ImportIssue> issues = new ArrayList<>();
		if (topicInvalid) {
			issues.add(ImportIssue.of(ImportIssueCode.TOPIC_INVALID));
		}
		String term = required(raw.term(), "term", TERM_MAX, issues);

		MeaningNormalizer.Result meaning = MeaningNormalizer.normalize(raw.meaning(),
				options.stripMeaningParentheses());
		if (meaning.hadParentheses()) {
			issues.add(ImportIssue.of(options.stripMeaningParentheses() ? ImportIssueCode.MEANING_PARENTHESES_REMOVED
					: ImportIssueCode.MEANING_HAS_PARENTHESES, "meaning"));
		}
		String meaningText = required(meaning.meaning(), "meaning", MEANING_MAX, issues);

		String partOfSpeech = null;
		if (!collapse(raw.partOfSpeech()).isEmpty()) {
			partOfSpeech = PartOfSpeechMapper.map(raw.partOfSpeech()).orElse(null);
			if (partOfSpeech == null) {
				issues.add(ImportIssue.of(ImportIssueCode.PART_OF_SPEECH_UNKNOWN, "partOfSpeech"));
			}
		}
		String example = optional(raw.example(), "example", EXAMPLE_MAX, issues);
		String exampleMeaning = optional(raw.exampleMeaning(), "exampleMeaning", EXAMPLE_MAX, issues);

		if (!term.isEmpty()) {
			String termKey = key(term);
			if (!seen.add(termKey)) {
				issues.add(ImportIssue.of(ImportIssueCode.DUPLICATE_IN_FILE, "term"));
			}
			else if (existing.hasTerm(topicKey, termKey)) {
				issues.add(ImportIssue.of(ImportIssueCode.DUPLICATE_EXISTING, "term"));
			}
		}
		return new WordPreview(index, RowStatus.of(issues), List.copyOf(issues), term, partOfSpeech, meaningText,
				example, exampleMeaning);
	}

	// ------------------------------------------------------------------ ngữ pháp

	private static List<GrammarPreview> grammar(List<RawImport.Grammar> rawGrammar, ExistingContent existing,
			TenseIndex tenseIndex, Set<String> tenses) {
		List<GrammarPreview> result = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < rawGrammar.size(); i++) {
			RawImport.Grammar g = rawGrammar.get(i) == null ? new RawImport.Grammar(null, null, null, null, null)
					: rawGrammar.get(i);
			List<ImportIssue> issues = new ArrayList<>();
			String title = required(g.title(), "title", TITLE_MAX, issues);
			String formula = required(g.formula(), "formula", FORMULA_MAX, issues);
			String description = requiredText(g.description(), "description", issues);
			String example = requiredText(g.example(), "example", issues);
			String details = g.details() == null || g.details().isBlank() ? null : g.details();

			String matchedTense = null;
			if (!title.isEmpty()) {
				ParsedTitle parsed = GrammarTitleParser.parse(title);
				// Mẫu "Tên tiếng Việt (English name)": cặp ngoặc phải nằm ở cuối. "… + (not) to V" không phải tên.
				if (parsed.titleEn() == null || !title.endsWith(")")) {
					issues.add(ImportIssue.of(ImportIssueCode.TITLE_MISSING_ENGLISH, "title"));
				}
				matchedTense = tenseIndex.find(title).orElse(null);
				if (matchedTense != null) {
					issues.add(ImportIssue.of(ImportIssueCode.DUPLICATE_SYSTEM_TENSE, "title"));
					tenses.add(matchedTense);
				}
				else if (!seen.add(key(title))) {
					issues.add(ImportIssue.of(ImportIssueCode.DUPLICATE_IN_FILE, "title"));
				}
				else if (existing.customGrammarTitles().contains(key(title))) {
					issues.add(ImportIssue.of(ImportIssueCode.DUPLICATE_EXISTING, "title"));
				}
			}
			if (details != null) {
				detailsIssues(details, issues);
			}
			result.add(new GrammarPreview(i, RowStatus.of(issues), List.copyOf(issues), title, formula, description,
					example, details, matchedTense));
		}
		return List.copyOf(result);
	}

	/** Cú pháp dòng của bài học chi tiết (kiến trúc mục 7.4): cần có câu ví dụ, và mỗi dòng "> " có dòng "= " ngay sau. */
	private static void detailsIssues(String details, List<ImportIssue> issues) {
		String[] lines = details.replace("\r", "").split("\n", -1);
		boolean hasExample = false;
		boolean missingMeaning = false;
		for (int i = 0; i < lines.length; i++) {
			if (lines[i].startsWith("> ")) {
				hasExample = true;
				if (i + 1 >= lines.length || !lines[i + 1].startsWith("= ")) {
					missingMeaning = true;
				}
			}
		}
		if (!hasExample) {
			issues.add(ImportIssue.of(ImportIssueCode.DETAILS_NO_EXAMPLES, "details"));
		}
		if (missingMeaning) {
			issues.add(ImportIssue.of(ImportIssueCode.DETAILS_EXAMPLE_WITHOUT_MEANING, "details"));
		}
	}

	// ------------------------------------------------------------------ trường

	private static String required(String raw, String field, int max, List<ImportIssue> issues) {
		String value = collapse(raw);
		if (value.isEmpty()) {
			issues.add(ImportIssue.of(ImportIssueCode.REQUIRED, field));
		}
		else if (value.length() > max) {
			issues.add(ImportIssue.of(ImportIssueCode.TOO_LONG, field));
		}
		return value;
	}

	/** Trường bắt buộc không giới hạn độ dài và giữ xuống dòng (mô tả, ví dụ của cấu trúc): chỉ cắt hai đầu. */
	private static String requiredText(String raw, String field, List<ImportIssue> issues) {
		String value = raw == null ? "" : raw.strip();
		if (value.isEmpty()) {
			issues.add(ImportIssue.of(ImportIssueCode.REQUIRED, field));
		}
		return value;
	}

	private static String optional(String raw, String field, int max, List<ImportIssue> issues) {
		String value = collapse(raw);
		if (value.length() > max) {
			issues.add(ImportIssue.of(ImportIssueCode.TOO_LONG, field));
		}
		return value.isEmpty() ? null : value;
	}

	/**
	 * Tra thì hệ thống theo tên tiếng Anh, tên tiếng Việt, hoặc tiêu đề dạng "Tên tiếng Việt (English name)". Trả tên
	 * tiếng Anh chuẩn của thì.
	 */
	private static final class TenseIndex {

		private final Map<String, String> byName = new LinkedHashMap<>();

		TenseIndex(List<ExistingContent.Tense> tenses) {
			for (ExistingContent.Tense tense : tenses) {
				byName.put(key(tense.titleEn()), tense.titleEn());
				byName.put(key(tense.titleVi()), tense.titleEn());
			}
		}

		Optional<String> find(String name) {
			String whole = key(name);
			if (whole.isEmpty()) {
				return Optional.empty();
			}
			if (byName.containsKey(whole)) {
				return Optional.of(byName.get(whole));
			}
			ParsedTitle parsed = GrammarTitleParser.parse(name);
			if (parsed.titleEn() != null && byName.containsKey(key(parsed.titleEn()))) {
				return Optional.of(byName.get(key(parsed.titleEn())));
			}
			return Optional.empty();
		}

	}

}
