package com.vocasmart.domain.importing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Kiến trúc mục 7.8: bỏ khung ```json và chữ thừa quanh JSON mà Mistral thêm vào. */
class ImportJsonTest {

	@Test
	void plainJsonIsKept() {
		assertThat(ImportJson.extract("{\"a\": 1}")).contains("{\"a\": 1}");
	}

	@Test
	void removesJsonFence() {
		assertThat(ImportJson.extract("```json\n{\"a\": {\"b\": 2}}\n```")).contains("{\"a\": {\"b\": 2}}");
	}

	@Test
	void removesTextAroundFence() {
		String content = "Đây là dữ liệu của bạn:\n```json\n{\"a\": 1}\n```\nĐã xuất ngày 1: 12 từ.";
		assertThat(ImportJson.extract(content)).contains("{\"a\": 1}");
	}

	@Test
	void removesTextAroundJsonWithoutFence() {
		assertThat(ImportJson.extract("Kết quả: {\"a\": 1} xong.")).contains("{\"a\": 1}");
	}

	@Test
	void fenceWithoutLanguageWorks() {
		assertThat(ImportJson.extract("```\n{\"a\": 1}\n```")).contains("{\"a\": 1}");
	}

	@Test
	void noBracesMeansNothing() {
		assertThat(ImportJson.extract("không có JSON")).isEmpty();
		assertThat(ImportJson.extract(null)).isEmpty();
	}

}
