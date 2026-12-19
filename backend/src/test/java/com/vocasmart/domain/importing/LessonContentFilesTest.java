package com.vocasmart.domain.importing;

import static com.vocasmart.domain.importing.ImportFixtures.NOTHING;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import com.vocasmart.domain.grading.AnswerGrader;
import com.vocasmart.domain.importing.ImportPreview.WordPreview;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Bài học soạn sẵn ở {@code database/content/lessons/} phải nhập được sạch: không lỗi, không cảnh báo, không trùng
 * trong file, và mọi nghĩa đều được {@link AnswerGrader} chấm đúng khi gõ lại nguyên văn. Trường {@code exercises} là
 * phần mở rộng cho module Luyện tập, importer v1 bỏ qua.
 */
class LessonContentFilesTest {

	private static final Path DIR = Path.of("..", "database", "content", "lessons");

	private static final JsonMapper JSON = JsonMapper.builder()
		.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
		.build();

	@TestFactory
	Stream<DynamicTest> everyLessonFileImportsCleanly() throws IOException {
		List<Path> files;
		try (Stream<Path> list = Files.list(DIR)) {
			files = list.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
		}
		assertThat(files).isNotEmpty();
		Set<String> seenTerms = new HashSet<>();
		return files.stream().map(file -> DynamicTest.dynamicTest(file.getFileName().toString(), () -> {
			String json = ImportJson.extract(Files.readString(file, StandardCharsets.UTF_8)).orElseThrow();
			ImportPreview preview = ImportValidator.validate(JSON.readValue(json, RawImport.File.class),
					ImportOptions.defaults(), NOTHING);

			assertThat(preview.fileValid()).as("file hợp lệ").isTrue();
			assertThat(preview.fileIssues()).as("cảnh báo cấp file").isEmpty();
			assertThat(preview.topics()).hasSize(2);
			for (ImportPreview.TopicPreview topic : preview.topics()) {
				assertThat(topic.issues()).as(topic.name()).isEmpty();
				for (WordPreview word : topic.words()) {
					assertThat(word.status()).as(word.term() + " " + word.issues()).isEqualTo(RowStatus.NEW);
					assertThat(AnswerGrader.isCorrect(word.meaning(), word.meaning())).as(word.term()).isTrue();
					assertThat(seenTerms.add(ImportValidator.key(word.term()))).as("trùng giữa các file: " + word.term())
						.isTrue();
				}
			}
			assertThat(preview.grammar()).hasSize(2)
				.allSatisfy(g -> assertThat(g.status()).as(g.title() + " " + g.issues()).isEqualTo(RowStatus.NEW));
			assertThat(preview.importableCount()).isEqualTo(preview.topics()
				.stream()
				.mapToInt(t -> t.words().size())
				.sum() + 2);
		}));
	}

}
