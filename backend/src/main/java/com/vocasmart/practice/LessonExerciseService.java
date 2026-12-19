package com.vocasmart.practice;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.domain.practice.ExerciseValidator;

/**
 * Lưu và đọc bài tập soạn sẵn của buổi học. Gọi từ {@code ImportService} trong transaction nhập: câu đã có trong buổi
 * (cùng câu hỏi và cùng câu nghe) thì bỏ qua, nên nhập lại file không tạo bản sao.
 */
@Service
public class LessonExerciseService {

	private final LessonExerciseRepository exercises;

	private final Clock clock;

	LessonExerciseService(LessonExerciseRepository exercises, Clock clock) {
		this.exercises = exercises;
		this.clock = clock;
	}

	/** @return số câu đã thêm */
	@Transactional
	public int importExercises(UUID userId, UUID lessonId, UUID importBatchId, List<ExerciseValidator.Valid> valid) {
		if (valid.isEmpty()) {
			return 0;
		}
		List<LessonExercise> existing = exercises.findByUserIdAndLessonIdOrderByPositionAscIdAsc(userId, lessonId);
		Set<String> keys = new HashSet<>();
		int position = 0;
		for (LessonExercise e : existing) {
			keys.add(key(e.getQuestion(), e.getAudioText()));
			position = Math.max(position, e.getPosition() + 1);
		}
		int created = 0;
		for (ExerciseValidator.Valid v : valid) {
			if (!keys.add(key(v.question(), v.audioText()))) {
				continue;
			}
			exercises.saveAndFlush(new LessonExercise(userId, lessonId, importBatchId, position++, v.skill(),
					v.toeicPart(), v.question(), v.audioText(), v.options(), v.answer(), v.explanation(),
					clock.instant()));
			created++;
		}
		return created;
	}

	@Transactional(readOnly = true)
	public List<LessonExercise> listInLesson(UUID userId, UUID lessonId) {
		return exercises.findByUserIdAndLessonIdOrderByPositionAscIdAsc(userId, lessonId);
	}

	private static String key(String question, String audioText) {
		return norm(question) + "\u0000" + norm(audioText);
	}

	private static String norm(String text) {
		return text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
	}

}
