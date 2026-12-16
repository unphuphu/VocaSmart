package com.vocasmart.domain.importing;

import static com.vocasmart.domain.importing.ImportFixtures.NOTHING;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.vocasmart.domain.grading.AnswerGrader;
import com.vocasmart.domain.importing.ImportPreview.WordPreview;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * File Mistral xuất thật khi thử ngày 16/12/2026 ({@code src/test/resources/import/}): bốn file dạng thử đầu tiên
 * ({@code day} + {@code category} + {@code words}) và một file dạng mới ({@code session} + {@code topics}). Jackson chỉ
 * dùng trong test để đọc file; validator không biết JSON.
 */
class ImportValidatorMistralFilesTest {

	private static final JsonMapper JSON = JsonMapper.builder()
		.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
		.build();

	private static String read(String name) throws IOException {
		try (InputStream in = ImportValidatorMistralFilesTest.class.getResourceAsStream("/import/" + name)) {
			assertThat(in).as(name).isNotNull();
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private static ImportPreview preview(String name, ImportOptions options) throws IOException {
		String json = ImportJson.extract(read(name)).orElseThrow();
		return ImportValidator.validate(JSON.readValue(json, RawImport.File.class), options, NOTHING);
	}

	private static WordPreview word(ImportPreview preview, String term) {
		return preview.topics()
			.stream()
			.flatMap(t -> t.words().stream())
			.filter(w -> w.term().equals(term))
			.findFirst()
			.orElseThrow();
	}

	@Test
	void day1FirstExportWarnsAboutParenthesesAndStripsThem() throws IOException {
		ImportPreview preview = preview("mistral-day01-v1-parentheses.json", ImportOptions.defaults());

		assertThat(preview.fileValid()).isTrue();
		assertThat(preview.session()).isEqualTo(1);
		assertThat(preview.topics()).singleElement()
			.satisfies(t -> assertThat(t.name()).isEqualTo("Ngày 01 - Giới thiệu bản thân"));
		assertThat(preview.topics().get(0).words()).hasSize(12);
		for (String term : List.of("introduce", "meet", "live")) {
			assertThat(word(preview, term).issues()).as(term)
				.containsExactly(ImportIssue.of(ImportIssueCode.MEANING_PARENTHESES_REMOVED, "meaning"));
		}
		assertThat(word(preview, "introduce").meaning()).isEqualTo("giới thiệu");
		assertThat(word(preview, "meet").meaning()).isEqualTo("gặp");
		assertThat(word(preview, "live").meaning()).isEqualTo("sống, ở");
		assertThat(preview.importableCount()).isEqualTo(12);
	}

	@Test
	void strippedMeaningsAreGradedCorrectly() throws IOException {
		ImportPreview stripped = preview("mistral-day01-v1-parentheses.json", ImportOptions.defaults());
		ImportPreview kept = preview("mistral-day01-v1-parentheses.json", new ImportOptions(false));
		Map<String, String> answers = Map.of("introduce", "giới thiệu", "meet", "gặp", "live", "ở");

		answers.forEach((term, answer) -> {
			assertThat(AnswerGrader.isCorrect(answer, word(stripped, term).meaning())).as(term).isTrue();
			assertThat(AnswerGrader.isCorrect(answer, word(kept, term).meaning())).as(term + " (giữ ngoặc)").isFalse();
		});
	}

	@Test
	void day1SecondExportIsClean() throws IOException {
		ImportPreview preview = preview("mistral-day01-v2.json", ImportOptions.defaults());

		assertThat(preview.fileIssues()).containsExactly(ImportIssue.of(ImportIssueCode.LEGACY_FORMAT, "topics"));
		assertThat(preview.topics().get(0).words()).allSatisfy(w -> assertThat(w.status()).isEqualTo(RowStatus.NEW));
	}

	@Test
	void day20FirstExportFlagsRepeatedMeaningAndTitles() throws IOException {
		ImportPreview preview = preview("mistral-day20-v1.json", ImportOptions.defaults());

		assertThat(preview.topics().get(0).words()).hasSize(44);
		assertThat(word(preview, "online").meaning()).isEqualTo("trực tuyến");
		assertThat(preview.grammar()).hasSize(2).allSatisfy(g -> {
			assertThat(g.issues()).extracting(ImportIssue::code)
				.contains(ImportIssueCode.TITLE_MISSING_ENGLISH, ImportIssueCode.DETAILS_NO_EXAMPLES);
			assertThat(g.status()).isEqualTo(RowStatus.WARNING);
		});
	}

	@Test
	void session20NewFormatSplitsTopicsAndRejectsTooLongTitle() throws IOException {
		ImportPreview preview = preview("mistral-session20-v3-topics.json", ImportOptions.defaults());

		assertThat(preview.fileValid()).isTrue();
		assertThat(preview.fileIssues()).isEmpty();
		assertThat(preview.session()).isEqualTo(20);
		assertThat(preview.studiedFrom()).isEqualTo(java.time.LocalDate.of(2026, 11, 26));
		assertThat(preview.studiedTo()).isEqualTo(java.time.LocalDate.of(2026, 11, 27));
		assertThat(preview.tenses()).isEmpty();
		assertThat(preview.topics()).extracting(ImportPreview.TopicPreview::name)
			.containsExactly("Máy tính & Internet", "Bưu điện & gửi hàng");
		assertThat(preview.topics()).extracting(t -> t.words().size()).containsExactly(22, 23);
		assertThat(preview.topics()).allSatisfy(
				t -> assertThat(t.words()).allSatisfy(w -> assertThat(w.status()).isEqualTo(RowStatus.NEW)));

		// Tiêu đề 125 ký tự (tên tiếng Anh quá dài) vượt giới hạn 120: dòng đó lỗi, phần còn lại vẫn nhập được.
		assertThat(preview.grammar().get(0).issues()).containsExactly(ImportIssue.of(ImportIssueCode.TOO_LONG, "title"));
		assertThat(preview.grammar().get(1).status()).isEqualTo(RowStatus.NEW);
		assertThat(preview.importableCount()).isEqualTo(46);
	}

	@Test
	void day20FencedExportIsReadAndDetailsStayVerbatim() throws IOException {
		String content = read("mistral-day20-v2-fenced.json");
		assertThat(content).startsWith("```json");

		ImportPreview preview = preview("mistral-day20-v2-fenced.json", ImportOptions.defaults());

		assertThat(preview.fileValid()).isTrue();
		assertThat(preview.session()).isEqualTo(20);
		assertThat(preview.topics().get(0).words()).hasSize(44)
			.allSatisfy(w -> assertThat(w.status()).isEqualTo(RowStatus.NEW));
		assertThat(preview.grammar()).hasSize(2)
			.allSatisfy(g -> assertThat(g.status()).isEqualTo(RowStatus.NEW));
		assertThat(preview.grammar().get(0).title()).isEqualTo("Động từ sai khiến (Causative Verbs)");

		RawImport.File raw = JSON.readValue(ImportJson.extract(content).orElseThrow(), RawImport.File.class);
		assertThat(preview.grammar().get(0).details()).isEqualTo(raw.grammar().get(0).details());
		assertThat(preview.grammar().get(1).details()).isEqualTo(raw.grammar().get(1).details());
		assertThat(preview.importableCount()).isEqualTo(46);
	}

}
