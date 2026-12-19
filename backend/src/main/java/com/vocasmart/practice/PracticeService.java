package com.vocasmart.practice;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.common.error.ApiException;
import com.vocasmart.domain.practice.PracticeGenerator;
import com.vocasmart.lesson.LessonService;
import com.vocasmart.practice.dto.PracticeCheckRequest;
import com.vocasmart.practice.dto.PracticeCheckResult;
import com.vocasmart.practice.dto.PracticeSet;
import com.vocasmart.vocabulary.WordService;
import com.vocasmart.vocabulary.dto.WordResponse;

/**
 * Luyện tập trắc nghiệm theo buổi, không lưu phiên: bộ câu sinh lại được từ {@code seed} và danh sách từ của buổi
 * (theo thứ tự tạo), nên chấm ở server mà không cần bảng mới. Luyện tập không đổi lịch ôn Leitner, streak hay mục
 * tiêu ngày.
 */
@Service
public class PracticeService {

	private final LessonService lessons;

	private final WordService words;

	private final SecureRandom random = new SecureRandom();

	public PracticeService(LessonService lessons, WordService words) {
		this.lessons = lessons;
		this.words = words;
	}

	@Transactional(readOnly = true)
	public PracticeSet create(UUID userId, int session, int count) {
		List<WordResponse> inLesson = wordsOf(userId, session);
		int seed = random.nextInt(1, Integer.MAX_VALUE);
		List<PracticeGenerator.Question> questions = PracticeGenerator.generate(items(inLesson), seed, count);
		return new PracticeSet(session, seed, count, inLesson.size(),
				questions.stream()
					.map(q -> new PracticeSet.Question(q.index(), q.type(), UUID.fromString(q.itemId()), q.prompt(),
							q.options()))
					.toList());
	}

	/** Câu không còn trong bộ (từ của buổi đã đổi từ lúc tạo) ⇒ 404, client bắt đầu bộ mới. */
	@Transactional(readOnly = true)
	public PracticeCheckResult check(UUID userId, int session, PracticeCheckRequest request) {
		List<WordResponse> inLesson = wordsOf(userId, session);
		List<PracticeGenerator.Question> questions = PracticeGenerator.generate(items(inLesson), request.seed(),
				request.count());
		if (request.index() >= questions.size()) {
			throw ApiException.notFound();
		}
		PracticeGenerator.Question question = questions.get(request.index());
		Map<String, WordResponse> byId = inLesson.stream()
			.collect(Collectors.toMap(w -> w.id().toString(), Function.identity(), (a, b) -> a));
		WordResponse word = byId.get(question.itemId());
		return new PracticeCheckResult(question.index(), request.choice() == question.answer(), question.answer(),
				word.term(), word.meaning(), word.example(), word.exampleMeaning());
	}

	private List<WordResponse> wordsOf(UUID userId, int session) {
		return words.listInLesson(userId, lessons.lessonId(userId, session));
	}

	private static List<PracticeGenerator.Item> items(List<WordResponse> words) {
		return words.stream()
			.map(w -> new PracticeGenerator.Item(w.id().toString(), w.term(),
					w.partOfSpeech() == null ? null : w.partOfSpeech().name(), w.meaning(), w.example()))
			.toList();
	}

}
