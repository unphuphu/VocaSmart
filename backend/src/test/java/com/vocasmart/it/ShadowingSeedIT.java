package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Seed 9 bài Shadowing (V6, PLAN Task 38, PRD 4.8, Q33, Q50): 3 chủ đề × 3 bài, mỗi bài 4–8 câu có nghĩa tiếng Việt,
 * mọi câu có file âm thanh mẫu và độ dài đo từ file. Chỉ đếm bài có {@code sort_order} 1–3 vì test khác có thể chèn
 * thêm bài với thứ tự lớn hơn.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ShadowingSeedIT {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void seedsThreeLessonsPerTopic() {
		List<Map<String, Object>> rows = jdbc.queryForList("""
				select topic, count(*) as lessons from shadowing_lesson
				where sort_order between 1 and 3 group by topic order by topic""");
		assertThat(rows).extracting(r -> r.get("topic")).containsExactly("DAILY", "IELTS", "OFFICE");
		assertThat(rows).allSatisfy(r -> assertThat(((Number) r.get("lessons")).intValue()).isEqualTo(3));
	}

	@Test
	void everySeededLessonHasFourToEightConsecutiveSentences() {
		List<Map<String, Object>> rows = jdbc.queryForList("""
				select l.topic, l.sort_order, count(s.id) as sentences, max(s.position) as last_position
				from shadowing_lesson l join shadowing_sentence s on s.lesson_id = l.id
				where l.sort_order between 1 and 3
				group by l.topic, l.sort_order""");
		assertThat(rows).hasSize(9);
		assertThat(rows).allSatisfy(r -> {
			int count = ((Number) r.get("sentences")).intValue();
			assertThat(count).isBetween(4, 8);
			assertThat(((Number) r.get("last_position")).intValue()).isEqualTo(count);
		});
	}

	@Test
	void everySeededSentenceHasAudioAndDuration() {
		Integer missing = jdbc.queryForObject("""
				select count(*) from shadowing_sentence s join shadowing_lesson l on l.id = s.lesson_id
				where l.sort_order between 1 and 3
				  and (s.audio_url is null
				       or s.audio_url !~ '^/audio/shadowing/(office|ielts|daily)-[1-3]/[0-9]{2}\\.mp3$'
				       or s.duration_ms < 500)""", Integer.class);
		assertThat(missing).isZero();
		Integer total = jdbc.queryForObject("""
				select count(*) from shadowing_sentence s join shadowing_lesson l on l.id = s.lesson_id
				where l.sort_order between 1 and 3""", Integer.class);
		assertThat(total).isEqualTo(56);
	}
}
