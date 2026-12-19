package com.vocasmart.domain.practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.vocasmart.domain.practice.PracticeGenerator.Skill;

/**
 * Kiểm tra trường {@code exercises} của file nhập bài học (spec {@code SPEC-lesson-practice.md}, giai đoạn 2). Câu
 * không hợp lệ bị bỏ qua, không làm hỏng cả file: {@code exercises} là phần mở rộng, importer v1 cũ bỏ qua nó.
 * <p>
 * Một câu hợp lệ khi: {@code type} thiếu hoặc là {@code MCQ}; có {@code question} hoặc {@code audioText}; 2–4 phương án
 * không rỗng, không trùng nhau; {@code answer} trỏ vào một phương án.
 */
public final class ExerciseValidator {

	public static final int MAX_EXERCISES = 30;

	public static final int MAX_TEXT = 500;

	public static final int MAX_OPTION = 120;

	/** Đúng như trong JSON, chưa kiểm tra; trường thiếu là {@code null}. */
	public record Raw(String type, String skill, Integer toeicPart, String question, String audioText,
			List<String> options, Integer answer, String explanation) {
	}

	/** Câu đã chuẩn hóa, sẵn để lưu. {@code question} hoặc {@code audioText} có thể {@code null} (không cả hai). */
	public record Valid(Skill skill, Integer toeicPart, String question, String audioText, List<String> options,
			int answer, String explanation) {
	}

	private ExerciseValidator() {
	}

	public static List<Valid> validate(List<Raw> raw) {
		if (raw == null) {
			return List.of();
		}
		List<Valid> result = new ArrayList<>();
		for (Raw r : raw) {
			if (result.size() == MAX_EXERCISES) {
				break;
			}
			if (r == null) {
				continue;
			}
			valid(r).ifPresent(result::add);
		}
		return List.copyOf(result);
	}

	private static Optional<Valid> valid(Raw r) {
		if (r.type() != null && !r.type().strip().equalsIgnoreCase("MCQ")) {
			return Optional.empty();
		}
		String question = text(r.question(), MAX_TEXT);
		String audio = text(r.audioText(), MAX_TEXT);
		if (question == null && audio == null) {
			return Optional.empty();
		}
		if (r.options() == null || r.options().size() < 2 || r.options().size() > PracticeGenerator.OPTIONS) {
			return Optional.empty();
		}
		List<String> options = new ArrayList<>();
		for (String o : r.options()) {
			// Phương án lưu mỗi dòng một cái, nên gộp mọi khoảng trắng (kể cả xuống dòng) thành một dấu cách.
			String option = o == null ? null : text(o.replaceAll("\\s+", " "), MAX_OPTION);
			if (option == null || options.stream().anyMatch(x -> x.equalsIgnoreCase(option))) {
				return Optional.empty();
			}
			options.add(option);
		}
		if (r.answer() == null || r.answer() < 0 || r.answer() >= options.size()) {
			return Optional.empty();
		}
		Skill skill = skill(r.skill(), audio != null);
		Integer part = r.toeicPart() != null && r.toeicPart() >= 1 && r.toeicPart() <= 7 ? r.toeicPart() : null;
		return Optional.of(new Valid(skill, part, question, audio, List.copyOf(options), r.answer(),
				text(r.explanation(), MAX_TEXT)));
	}

	private static Skill skill(String value, boolean listening) {
		if (value != null) {
			try {
				return Skill.valueOf(value.strip().toUpperCase(Locale.ROOT));
			}
			catch (IllegalArgumentException ex) {
				// Giá trị lạ: đoán theo có audioText hay không.
			}
		}
		return listening ? Skill.LISTENING : Skill.GRAMMAR;
	}

	/** Bỏ khoảng trắng hai đầu; rỗng ⇒ {@code null}; quá dài ⇒ cắt bớt. */
	private static String text(String value, int max) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String s = value.strip();
		return s.length() > max ? s.substring(0, max) : s;
	}

}
