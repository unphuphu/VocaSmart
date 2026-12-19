package com.vocasmart.domain.practice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sinh bộ câu luyện tập của một buổi (spec {@code SPEC-lesson-practice.md}). Hàm thuần, chỉ dùng JDK: cùng dữ liệu
 * vào (cùng thứ tự) và cùng {@code seed} luôn cho cùng bộ câu, nhờ vậy API chấm lại được mà không phải lưu phiên.
 * <p>
 * Ba bậc, xếp từ dễ tới khó trong bộ câu:
 * <ul>
 * <li>Nhận biết (trắc nghiệm): {@link Type#MEANING} chọn nghĩa, {@link Type#LISTEN} nghe chọn nghĩa.</li>
 * <li>Vận dụng (trắc nghiệm): {@link Type#TERM} chọn từ theo nghĩa, {@link Type#CLOZE} điền từ vào câu ví dụ (kiểu
 * TOEIC Part 5); rồi tới bài tập soạn sẵn trong file bài học: {@link Type#PART5}, {@link Type#PART2}.</li>
 * <li>Sản sinh (gõ, xếp): {@link Type#SPELL} gõ từ theo nghĩa, {@link Type#DICTATION} nghe rồi gõ từ, {@link Type#ORDER}
 * xếp lại câu ví dụ của từ hoặc của bài ngữ pháp.</li>
 * </ul>
 * Câu trắc nghiệm theo từ cần ít nhất {@value #MIN_WORDS} từ khác nhau; các dạng gõ, xếp câu và bài soạn sẵn thì không.
 */
public final class PracticeGenerator {

	/** Buổi cần ít nhất chừng này từ để câu trắc nghiệm theo từ có 4 phương án. */
	public static final int MIN_WORDS = 4;

	public static final int MAX_QUESTIONS = 120;

	public static final int OPTIONS = 4;

	public static final String BLANK = "___";

	/** Câu xếp lại có từ 4 tới 14 từ: ngắn hơn thì quá dễ, dài hơn thì khó bấm trên màn hình. */
	static final int ORDER_MIN_TOKENS = 4;

	static final int ORDER_MAX_TOKENS = 14;

	/** Bài soạn sẵn chiếm nhiều nhất một phần ba bộ câu (trừ khi các dạng khác thiếu dữ liệu). */
	static final int AUTHORED_SHARE_DIVISOR = 3;

	public enum Type {

		MEANING, LISTEN, TERM, CLOZE, PART5, PART2, SPELL, DICTATION, ORDER;

		/** Dạng trả lời bằng chỉ số phương án; các dạng còn lại trả lời bằng chữ gõ hoặc câu đã xếp. */
		public boolean choice() {
			return this != SPELL && this != DICTATION && this != ORDER;
		}

	}

	public enum Skill {

		GRAMMAR, VOCAB, LISTENING

	}

	/** Một từ của buổi; {@code partOfSpeech}, {@code example}, {@code exampleMeaning} có thể {@code null}. */
	public record Item(String id, String term, String partOfSpeech, String meaning, String example,
			String exampleMeaning) {

		public Item {
			Objects.requireNonNull(id);
			Objects.requireNonNull(term);
			Objects.requireNonNull(meaning);
		}

	}

	/** Câu tiếng Anh để xếp lại, kèm nghĩa (có thể {@code null}). */
	public record Sentence(String english, String meaning) {

		public Sentence {
			Objects.requireNonNull(english);
		}

	}

	/**
	 * Bài tập soạn sẵn (trường {@code exercises} của file nhập). {@code audioText} khác {@code null} ⇒ câu nghe Part 2:
	 * giọng đọc trình duyệt đọc câu hỏi, chữ ẩn tới khi trả lời.
	 */
	public record Authored(String id, Skill skill, String question, String audioText, List<String> options,
			int answer, String explanation) {

		public Authored {
			Objects.requireNonNull(id);
			options = List.copyOf(options);
		}

		boolean listening() {
			return audioText != null && !audioText.isBlank();
		}

	}

	/**
	 * Một câu hỏi. {@code answer} là chỉ số phương án đúng (dạng trắc nghiệm; -1 với dạng gõ, xếp câu),
	 * {@code answerText} là chữ đúng, {@code accepted} là mọi chữ được chấm đúng (dạng gõ: thêm từ đồng nghĩa trong buổi,
	 * cùng nghĩa). Ba trường này không gửi cho client. {@code tokens}: các mảnh câu đã xáo (dạng {@link Type#ORDER}).
	 * {@code hint}: chữ cái đầu và số chữ cái (dạng gõ).
	 */
	public record Question(int index, Type type, String itemId, String prompt, String hint, List<String> options,
			List<String> tokens, int answer, String answerText, List<String> accepted, String meaning,
			String explanation) {

		/** Chấm câu trả lời: dạng trắc nghiệm theo {@code choice}, dạng gõ và xếp câu theo {@code text}. */
		public boolean isCorrect(Integer choice, String text) {
			if (type.choice()) {
				return choice != null && choice == answer;
			}
			return accepted.stream().anyMatch(a -> typedCorrect(text, a));
		}

	}

	private record Draft(Type type, String itemId, String prompt, String hint, List<String> options,
			List<String> tokens, int answer, String answerText, List<String> accepted, String meaning,
			String explanation) {
	}

	private PracticeGenerator() {
	}

	/**
	 * @param items từ của buổi theo thứ tự cố định (service sắp theo thời điểm tạo rồi id)
	 * @param sentences câu ví dụ của bài ngữ pháp để xếp lại, thứ tự cố định
	 * @param authored bài tập soạn sẵn theo thứ tự trong file
	 * @param seed hạt giống ngẫu nhiên do server cấp
	 * @param count số câu muốn có; cắt về 1–{@value #MAX_QUESTIONS}; ít dữ liệu thì bộ câu ngắn hơn
	 */
	public static List<Question> generate(List<Item> items, List<Sentence> sentences, List<Authored> authored,
			long seed, int count) {
		Random random = new Random(seed);
		int wanted = Math.clamp(count, 1, MAX_QUESTIONS);
		List<Item> words = distinctByTerm(items);

		// Mỗi dạng một hàng đợi (đã xáo), lấy xoay vòng giữa các dạng trong cùng bậc cho đều.
		List<List<Draft>> recognise = new ArrayList<>();
		List<List<Draft>> apply = new ArrayList<>();
		List<List<Draft>> produce = new ArrayList<>();
		if (words.size() >= MIN_WORDS) {
			recognise.add(choiceDrafts(Type.MEANING, words, random));
			recognise.add(choiceDrafts(Type.LISTEN, words, random));
			apply.add(choiceDrafts(Type.TERM, words, random));
			apply.add(choiceDrafts(Type.CLOZE, words, random));
		}
		produce.add(typedDrafts(Type.SPELL, words, random));
		produce.add(typedDrafts(Type.DICTATION, words, random));
		produce.add(orderDrafts(words, sentences, random));
		List<Draft> authoredDrafts = authoredDrafts(authored, random);

		int authoredTake = Math.min(authoredDrafts.size(), Math.max(wanted / AUTHORED_SHARE_DIVISOR, 1));
		int rest = wanted - authoredTake;
		int[] quota = { Math.round(rest * 0.35f), Math.round(rest * 0.35f), 0 };
		quota[2] = rest - quota[0] - quota[1];
		List<List<List<Draft>>> tiers = List.of(recognise, apply, produce);
		List<List<Draft>> picked = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		// Bậc thiếu dữ liệu thì phần thiếu chuyển sang bậc khác, rồi sang bài soạn sẵn.
		int missing = 0;
		for (int t = 0; t < 3; t++) {
			picked.get(t).addAll(roundRobin(tiers.get(t), quota[t]));
			missing += quota[t] - picked.get(t).size();
		}
		for (int t = 0; t < 3 && missing > 0; t++) {
			List<Draft> more = roundRobin(tiers.get(t), missing);
			picked.get(t).addAll(more);
			missing -= more.size();
		}
		int authoredExtra = Math.min(missing, authoredDrafts.size() - authoredTake);
		List<Draft> authoredPicked = authoredDrafts.subList(0, authoredTake + authoredExtra);

		List<Draft> ordered = new ArrayList<>();
		ordered.addAll(picked.get(0));
		ordered.addAll(picked.get(1));
		ordered.addAll(authoredPicked);
		ordered.addAll(picked.get(2));
		List<Question> questions = new ArrayList<>(ordered.size());
		for (Draft d : ordered) {
			questions.add(new Question(questions.size(), d.type(), d.itemId(), d.prompt(), d.hint(), d.options(),
					d.tokens(), d.answer(), d.answerText(), d.accepted(), d.meaning(), d.explanation()));
		}
		return List.copyOf(questions);
	}

	/** Chấm câu gõ (từ hoặc câu đã xếp): không phân biệt hoa thường, khoảng trắng thừa, dấu gạch nối và nháy cong. */
	public static boolean typedCorrect(String answer, String expected) {
		if (answer == null || expected == null) {
			return false;
		}
		String a = normalize(answer);
		return !a.isEmpty() && a.equals(normalize(expected));
	}

	/** Câu ví dụ trong bài ngữ pháp: mỗi dòng {@code > câu tiếng Anh}, dòng ngay sau {@code = nghĩa} (nếu có). */
	public static List<Sentence> sentencesFromDetails(String details) {
		if (details == null || details.isBlank()) {
			return List.of();
		}
		List<Sentence> result = new ArrayList<>();
		String[] lines = details.split("\\R");
		for (int i = 0; i < lines.length; i++) {
			String line = lines[i].strip();
			if (!line.startsWith(">")) {
				continue;
			}
			String english = line.substring(1).strip();
			String next = i + 1 < lines.length ? lines[i + 1].strip() : "";
			String meaning = next.startsWith("=") ? next.substring(1).strip() : null;
			if (!english.isEmpty()) {
				result.add(new Sentence(english, meaning));
			}
		}
		return result;
	}

	/** Câu ví dụ với từ (hoặc dạng thêm -s/-es) thay bằng {@value #BLANK}; không có thì rỗng. */
	static Optional<String> cloze(Item item) {
		if (item.example() == null || item.example().isBlank()) {
			return Optional.empty();
		}
		Pattern pattern = Pattern.compile(
				"(?<![\\p{L}\\p{N}])" + Pattern.quote(item.term().strip()) + "(?:e?s)?(?![\\p{L}\\p{N}])",
				Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
		Matcher matcher = pattern.matcher(item.example());
		if (!matcher.find()) {
			return Optional.empty();
		}
		return Optional
			.of(item.example().substring(0, matcher.start()) + BLANK + item.example().substring(matcher.end()));
	}

	/** Gợi ý cho dạng gõ: giữ chữ cái đầu, mỗi chữ cái còn lại thành {@code _}, giữ khoảng trắng và gạch nối. */
	static String hint(String term) {
		String t = term.strip();
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < t.length(); i++) {
			char c = t.charAt(i);
			sb.append(i == 0 || !Character.isLetterOrDigit(c) ? c : '_');
		}
		return sb.toString();
	}

	// ------------------------------------------------------------------ từng dạng

	private static List<Draft> choiceDrafts(Type type, List<Item> words, Random random) {
		List<Draft> drafts = new ArrayList<>();
		for (Item target : shuffled(words, random)) {
			Optional<String> cloze = type == Type.CLOZE ? cloze(target) : Optional.empty();
			if (type == Type.CLOZE && cloze.isEmpty()) {
				continue;
			}
			boolean asksTerm = type == Type.TERM || type == Type.CLOZE;
			List<String> options = options(target, words, asksTerm, random);
			if (options.size() < 2) {
				continue;
			}
			String correct = asksTerm ? target.term() : target.meaning();
			String prompt = switch (type) {
				case TERM -> target.meaning();
				case CLOZE -> cloze.orElseThrow();
				default -> target.term();
			};
			drafts.add(new Draft(type, target.id(), prompt, null, List.copyOf(options), List.of(),
					options.indexOf(correct), correct, List.of(correct), target.meaning(), null));
		}
		return drafts;
	}

	private static List<Draft> typedDrafts(Type type, List<Item> words, Random random) {
		List<Draft> drafts = new ArrayList<>();
		for (Item target : shuffled(words, random)) {
			String prompt = type == Type.SPELL ? target.meaning() : target.term();
			// Gõ theo nghĩa: từ đồng nghĩa trong buổi (package, parcel cùng nghĩa "bưu kiện") cũng đúng.
			List<String> accepted = type == Type.DICTATION ? List.of(target.term())
					: words.stream()
						.filter(w -> key(w.meaning()).equals(key(target.meaning())))
						.map(Item::term)
						.toList();
			drafts.add(new Draft(type, target.id(), prompt, hint(target.term()), List.of(), List.of(), -1,
					target.term(), accepted, target.meaning(), null));
		}
		return drafts;
	}

	private static List<Draft> orderDrafts(List<Item> words, List<Sentence> sentences, Random random) {
		List<Sentence> all = new ArrayList<>();
		for (Item w : words) {
			if (w.example() != null && !w.example().isBlank()) {
				all.add(new Sentence(w.example().strip(), w.exampleMeaning()));
			}
		}
		all.addAll(sentences);
		Set<String> seen = new HashSet<>();
		List<Draft> drafts = new ArrayList<>();
		for (Sentence s : shuffled(all, random)) {
			List<String> tokens = List.of(s.english().strip().split("\\s+"));
			if (tokens.size() < ORDER_MIN_TOKENS || tokens.size() > ORDER_MAX_TOKENS
					|| !seen.add(normalize(s.english()))) {
				continue;
			}
			List<String> mixed = new ArrayList<>(tokens);
			Collections.shuffle(mixed, random);
			if (mixed.equals(tokens)) {
				Collections.rotate(mixed, 1);
			}
			String sentence = String.join(" ", tokens);
			drafts.add(new Draft(Type.ORDER, null, s.meaning(), null, List.of(), List.copyOf(mixed), -1, sentence,
					List.of(sentence), s.meaning(), null));
		}
		return drafts;
	}

	private static List<Draft> authoredDrafts(List<Authored> authored, Random random) {
		List<Draft> drafts = new ArrayList<>();
		for (Authored a : authored) {
			if (a.options().size() < 2 || a.answer() < 0 || a.answer() >= a.options().size()) {
				continue;
			}
			Type type = a.listening() ? Type.PART2 : Type.PART5;
			String prompt = a.listening() ? a.audioText() : a.question();
			if (prompt == null || prompt.isBlank()) {
				continue;
			}
			String correct = a.options().get(a.answer());
			drafts.add(new Draft(type, a.id(), prompt, null, a.options(), List.of(), a.answer(), correct,
					List.of(correct), null, a.explanation()));
		}
		return shuffled(drafts, random);
	}

	/** Lấy tối đa {@code n} câu, xoay vòng giữa các hàng đợi; hàng đợi nào hết thì bỏ qua. */
	private static List<Draft> roundRobin(List<List<Draft>> queues, int n) {
		List<Draft> result = new ArrayList<>();
		boolean progressed = true;
		while (result.size() < n && progressed) {
			progressed = false;
			for (List<Draft> queue : queues) {
				if (result.size() == n) {
					break;
				}
				if (!queue.isEmpty()) {
					result.add(queue.removeFirst());
					progressed = true;
				}
			}
		}
		return result;
	}

	private static List<String> options(Item target, List<Item> all, boolean asksTerm, Random random) {
		List<Item> others = new ArrayList<>(all);
		others.remove(target);
		Collections.shuffle(others, random);
		// Cùng từ loại lên trước để phương án nhiễu khó hơn; sort ổn định nên vẫn giữ thứ tự đã xáo.
		others.sort((a, b) -> Boolean.compare(!samePos(a, target), !samePos(b, target)));

		String correct = asksTerm ? target.term() : target.meaning();
		List<String> options = new ArrayList<>(OPTIONS);
		Set<String> keys = new HashSet<>();
		options.add(correct);
		keys.add(key(correct));
		for (Item other : others) {
			if (options.size() == OPTIONS) {
				break;
			}
			// Từ đồng nghĩa (package, parcel cùng nghĩa "bưu kiện") sẽ thành hai đáp án đúng, nên bỏ.
			if (key(other.meaning()).equals(key(target.meaning()))) {
				continue;
			}
			String text = asksTerm ? other.term() : other.meaning();
			if (keys.add(key(text))) {
				options.add(text);
			}
		}
		Collections.shuffle(options, random);
		return options;
	}

	private static <T> List<T> shuffled(List<T> list, Random random) {
		List<T> copy = new ArrayList<>(list);
		Collections.shuffle(copy, random);
		return copy;
	}

	private static boolean samePos(Item a, Item b) {
		return a.partOfSpeech() != null && a.partOfSpeech().equals(b.partOfSpeech());
	}

	private static List<Item> distinctByTerm(List<Item> items) {
		Set<String> seen = new HashSet<>();
		List<Item> result = new ArrayList<>();
		for (Item item : items) {
			if (seen.add(key(item.term()))) {
				result.add(item);
			}
		}
		return result;
	}

	private static String key(String text) {
		return text.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
	}

	private static String normalize(String text) {
		return text.replace('\u2019', '\'')
			.replace('\u2018', '\'')
			.replace('-', ' ')
			.strip()
			.toLowerCase(Locale.ROOT)
			.replaceAll("\\s+", " ");
	}

}
