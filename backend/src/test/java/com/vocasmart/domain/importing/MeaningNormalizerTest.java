package com.vocasmart.domain.importing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Spec Nhập bài học: nghĩa lặp, phần trong ngoặc (lỗi thật của file Mistral thử ngày 16/12/2026). */
class MeaningNormalizerTest {

	@Test
	void removesRepeatedMeaning() {
		assertThat(MeaningNormalizer.normalize("trực tuyến, trực tuyến", true).meaning()).isEqualTo("trực tuyến");
	}

	@Test
	void repeatedMeaningIgnoresCaseAndSpaces() {
		assertThat(MeaningNormalizer.normalize("Sạc ,  sạc,sạc pin", true).meaning()).isEqualTo("Sạc, sạc pin");
	}

	@Test
	void stripsParenthesesWhenAsked() {
		MeaningNormalizer.Result result = MeaningNormalizer.normalize("giới thiệu (bản thân ai đó lần đầu)", true);
		assertThat(result.meaning()).isEqualTo("giới thiệu");
		assertThat(result.hadParentheses()).isTrue();
	}

	@Test
	void stripsParenthesesInsideOneOfSeveralMeanings() {
		assertThat(MeaningNormalizer.normalize("sống, ở (tại một nơi)", true).meaning()).isEqualTo("sống, ở");
		assertThat(MeaningNormalizer.normalize("gặp (ai đó lần đầu hoặc gặp gỡ)", true).meaning()).isEqualTo("gặp");
	}

	@Test
	void nestedParenthesesAreStrippedWhole() {
		assertThat(MeaningNormalizer.normalize("cân (đo (khối lượng)) hàng", true).meaning()).isEqualTo("cân hàng");
	}

	@Test
	void keepsParenthesesWhenNotAsked() {
		MeaningNormalizer.Result result = MeaningNormalizer.normalize("sống, ở (tại một nơi)", false);
		assertThat(result.meaning()).isEqualTo("sống, ở (tại một nơi)");
		assertThat(result.hadParentheses()).isTrue();
	}

	@Test
	void meaningMadeOnlyOfParenthesesBecomesEmpty() {
		assertThat(MeaningNormalizer.normalize("(không rõ)", true).meaning()).isEmpty();
	}

	@Test
	void plainMeaningIsUnchanged() {
		MeaningNormalizer.Result result = MeaningNormalizer.normalize("bưu kiện, gói hàng", true);
		assertThat(result.meaning()).isEqualTo("bưu kiện, gói hàng");
		assertThat(result.hadParentheses()).isFalse();
	}

}
