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
 * Sinh bộ câu luyện tập trắc nghiệm từ các từ của một buổi học (spec {@code SPEC-lesson-practice.md}). Hàm thuần, chỉ
 * dùng JDK: cùng danh sách từ (cùng thứ tự) và cùng {@code seed} luôn cho cùng bộ câu, nhờ vậy API chấm lại được mà
 * không phải lưu phiên.
 * <p>
 * Bốn dạng câu, xoay vòng theo thứ tự:
 * <ul>
 * <li>{@link Type#MEANING}: cho từ tiếng Anh, chọn nghĩa tiếng Việt.</li>
 * <li>{@link Type#TERM}: cho nghĩa tiếng Việt, chọn từ tiếng Anh.</li>
 * <li>{@link Type#CLOZE}: câu ví dụ có chỗ trống, chọn từ điền vào (kiểu TOEIC Part 5). Từ không xuất hiện nguyên
 * dạng trong câu ví dụ thì đổi sang {@link Type#MEANING}.</li>
 * <li>{@link Type#LISTEN}: nghe từ (giọng đọc trình duyệt), chọn nghĩa; giao diện ẩn chữ tới khi trả lời.</li>
 * </ul>
 * Phương án nhiễu lấy từ các từ khác cùng buổi, ưu tiên cùng từ loại, không trùng chữ với đáp án.
 */
public final class PracticeGenerator {

	/** Buổi cần ít nhất chừng này từ để mỗi câu có 4 phương án. */
	public static final int MIN_WORDS = 4;

	public static final int MAX_QUESTIONS = 30;

	public static final int OPTIONS = 4;

	public static final String BLANK = "___";

	public enum Type {

		MEANING, TERM, CLOZE, LISTEN

	}

	/** Một từ của buổi; {@code partOfSpeech}, {@code example} có thể {@code null}. */
	public record Item(String id, String term, String partOfSpeech, String meaning, String example) {

		public Item {
			Objects.requireNonNull(id);
			Objects.requireNonNull(term);
			Objects.requireNonNull(meaning);
		}

	}

	/** Một câu hỏi; {@code answer} là chỉ số phương án đúng trong {@code options}, không gửi cho client. */
	public record Question(int index, Type type, String itemId, String prompt, List<String> options, int answer) {
	}

	private PracticeGenerator() {
	}

	/**
	 * @param items từ của buổi theo thứ tự cố định (service sắp theo thời điểm tạo rồi id)
	 * @param seed hạt giống ngẫu nhiên do server cấp
	 * @param count số câu muốn có; cắt về khoảng 1–{@value #MAX_QUESTIONS} và không quá số từ
	 * @return danh sách rỗng khi buổi có ít hơn {@value #MIN_WORDS} từ khác nhau
	 */
	public static List<Question> generate(List<Item> items, long seed, int count) {
		List<Item> distinct = distinctByTerm(items);
		if (distinct.size() < MIN_WORDS) {
			return List.of();
		}
		Random random = new Random(seed);
		List<Item> targets = new ArrayList<>(distinct);
		Collections.shuffle(targets, random);
		int wanted = Math.min(Math.clamp(count, 1, MAX_QUESTIONS), targets.size());
		Type[] types = Type.values();
		int offset = random.nextInt(types.length);

		List<Question> questions = new ArrayList<>(wanted);
		for (int i = 0; i < wanted; i++) {
			Item target = targets.get(i);
			Type type = types[(offset + i) % types.length];
			Optional<String> cloze = type == Type.CLOZE ? cloze(target) : Optional.empty();
			if (type == Type.CLOZE && cloze.isEmpty()) {
				type = Type.MEANING;
			}
			boolean asksTerm = type == Type.TERM || type == Type.CLOZE;
			List<String> options = options(target, distinct, asksTerm, random);
			String correct = asksTerm ? target.term() : target.meaning();
			String prompt = switch (type) {
				case MEANING, LISTEN -> target.term();
				case TERM -> target.meaning();
				case CLOZE -> cloze.orElseThrow();
			};
			questions.add(new Question(i, type, target.id(), prompt, List.copyOf(options), options.indexOf(correct)));
		}
		return List.copyOf(questions);
	}

	/** Câu ví dụ với từ (hoặc dạng thêm -s/-es) thay bằng {@value #BLANK}; không có thì rỗng. */
	static Optional<String> cloze(Item item) {
		if (item.example() == null || item.example().isBlank()) {
			return Optional.empty();
		}
		Pattern pattern = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(item.term().strip()) + "(?:e?s)?(?![\\p{L}\\p{N}])",
				Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
		Matcher matcher = pattern.matcher(item.example());
		if (!matcher.find()) {
			return Optional.empty();
		}
		return Optional.of(item.example().substring(0, matcher.start()) + BLANK + item.example().substring(matcher.end()));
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

}
