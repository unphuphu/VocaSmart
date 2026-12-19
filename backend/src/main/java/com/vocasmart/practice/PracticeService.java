package com.vocasmart.practice;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.domain.practice.PracticeGenerator;
import com.vocasmart.grammar.GrammarService;
import com.vocasmart.grammar.dto.GrammarTopicResponse;
import com.vocasmart.lesson.LessonService;
import com.vocasmart.practice.dto.PracticeCheckRequest;
import com.vocasmart.practice.dto.PracticeCheckResult;
import com.vocasmart.practice.dto.PracticeFinishRequest;
import com.vocasmart.practice.dto.PracticeFinishResult;
import com.vocasmart.practice.dto.PracticeSet;
import com.vocasmart.vocabulary.WordService;
import com.vocasmart.vocabulary.dto.WordResponse;

/**
 * Luyện tập theo buổi, không lưu phiên: bộ câu sinh lại được từ {@code seed} và dữ liệu của buổi (từ, câu ví dụ ngữ
 * pháp, bài tập soạn sẵn, đều theo thứ tự cố định), nên chấm ở server mà không cần bảng phiên. Luyện tập không đổi lịch
 * ôn Leitner, streak hay mục tiêu ngày. Làm xong một bộ (Q63) chỉ ghi điểm cao nhất, ngày luyện tập và có thể đánh dấu
 * buổi *Đã học*.
 */
@Service
public class PracticeService {

	/** Ngưỡng đánh dấu buổi *Đã học* khi làm xong bộ câu (Q63). */
	public static final int PASS_PERCENT = 80;

	/** Bộ câu ngắn hơn không đủ để đánh dấu *Đã học* (bằng bộ nhỏ nhất ở màn Luyện tập). */
	public static final int PASS_MIN_QUESTIONS = 20;

	private final LessonService lessons;

	private final WordService words;

	private final GrammarService grammar;

	private final LessonExerciseService exercises;

	private final SecureRandom random = new SecureRandom();

	public PracticeService(LessonService lessons, WordService words, GrammarService grammar,
			LessonExerciseService exercises) {
		this.lessons = lessons;
		this.words = words;
		this.grammar = grammar;
		this.exercises = exercises;
	}

	/** Tạo bộ câu; buổi *Chưa học* thành *Đang học* (Q63). */
	@Transactional
	public PracticeSet create(UUID userId, int session, int count) {
		Content content = content(userId, session);
		lessons.markStarted(userId, content.lessonId());
		int seed = random.nextInt(1, Integer.MAX_VALUE);
		List<PracticeGenerator.Question> questions = generate(content, seed, count);
		return new PracticeSet(session, seed, count, content.words().size(), content.exercises().size(),
				questions.stream()
					.map(q -> new PracticeSet.Question(q.index(), q.type(), wordId(q), q.prompt(), q.hint(),
							q.options(), q.tokens()))
					.toList());
	}

	/** Câu không còn trong bộ (dữ liệu của buổi đã đổi từ lúc tạo) ⇒ 404, client bắt đầu bộ mới. */
	@Transactional(readOnly = true)
	public PracticeCheckResult check(UUID userId, int session, PracticeCheckRequest request) {
		Content content = content(userId, session);
		List<PracticeGenerator.Question> questions = generate(content, request.seed(), request.count());
		if (request.index() >= questions.size()) {
			throw ApiException.notFound();
		}
		PracticeGenerator.Question q = questions.get(request.index());
		boolean correct = q.isCorrect(request.choice(), request.answer());
		Integer answer = q.type().choice() ? q.answer() : null;
		UUID wordId = wordId(q);
		if (wordId != null) {
			Map<UUID, WordResponse> byId = content.words()
				.stream()
				.collect(Collectors.toMap(WordResponse::id, Function.identity(), (a, b) -> a));
			WordResponse word = byId.get(wordId);
			return new PracticeCheckResult(q.index(), correct, answer, q.answerText(), word.term(), word.meaning(),
					word.example(), word.exampleMeaning(), null);
		}
		return new PracticeCheckResult(q.index(), correct, answer, q.answerText(), null, q.meaning(), null, null,
				q.explanation());
	}

	/**
	 * Làm xong bộ câu (Q63): chấm lại mọi câu, ghi điểm cao nhất và ngày luyện tập; bộ từ {@value #PASS_MIN_QUESTIONS}
	 * câu đúng từ {@value #PASS_PERCENT}% ⇒ buổi *Đã học*. Câu ngoài bộ trong {@code answers} bị bỏ qua.
	 */
	@Transactional
	public PracticeFinishResult finish(UUID userId, int session, PracticeFinishRequest request) {
		Content content = content(userId, session);
		List<PracticeGenerator.Question> questions = generate(content, request.seed(), request.count());
		Map<Integer, PracticeFinishRequest.Answer> byIndex = request.answers()
			.stream()
			.collect(Collectors.toMap(PracticeFinishRequest.Answer::index, Function.identity(), (a, b) -> b));
		int correct = 0;
		for (PracticeGenerator.Question q : questions) {
			PracticeFinishRequest.Answer a = byIndex.get(q.index());
			if (a != null && q.isCorrect(a.choice(), a.answer())) {
				correct++;
			}
		}
		int total = questions.size();
		int percent = total == 0 ? 0 : correct * 100 / total;
		boolean passed = passed(total, percent);
		boolean changed = lessons.recordPractice(userId, session, percent, passed);
		return new PracticeFinishResult(correct, total, percent, passed, lessons.status(userId, session), changed);
	}

	/** Đạt ngưỡng *Đã học* (Q63). */
	static boolean passed(int total, int percent) {
		return total >= PASS_MIN_QUESTIONS && percent >= PASS_PERCENT;
	}

	private record Content(UUID lessonId, List<WordResponse> words, List<PracticeGenerator.Sentence> sentences,
			List<LessonExercise> exercises) {
	}

	private Content content(UUID userId, int session) {
		UUID lessonId = lessons.lessonId(userId, session);
		List<PracticeGenerator.Sentence> sentences = new ArrayList<>();
		for (GrammarTopicResponse topic : grammar.listInLesson(userId, lessonId)) {
			if (topic.exampleEn() != null && !topic.exampleEn().isBlank()) {
				sentences.add(new PracticeGenerator.Sentence(topic.exampleEn(), topic.exampleVi()));
			}
			sentences.addAll(PracticeGenerator.sentencesFromDetails(topic.details()));
		}
		return new Content(lessonId, words.listInLesson(userId, lessonId), sentences,
				exercises.listInLesson(userId, lessonId));
	}

	private static List<PracticeGenerator.Question> generate(Content content, long seed, int count) {
		List<PracticeGenerator.Item> items = content.words()
			.stream()
			.map(w -> new PracticeGenerator.Item(w.id().toString(), w.term(),
					w.partOfSpeech() == null ? null : w.partOfSpeech().name(), w.meaning(), w.example(),
					w.exampleMeaning()))
			.toList();
		List<PracticeGenerator.Authored> authored = content.exercises()
			.stream()
			.map(e -> new PracticeGenerator.Authored(e.getId().toString(), e.getSkill(), e.getQuestion(),
					e.getAudioText(), e.getOptions(), e.getAnswer(), e.getExplanation()))
			.toList();
		return PracticeGenerator.generate(items, content.sentences(), authored, seed, count);
	}

	/** Câu theo từ (trừ ORDER, PART5, PART2) mang id của từ. */
	private static UUID wordId(PracticeGenerator.Question q) {
		return switch (q.type()) {
			case ORDER, PART5, PART2 -> null;
			default -> UUID.fromString(q.itemId());
		};
	}

}
