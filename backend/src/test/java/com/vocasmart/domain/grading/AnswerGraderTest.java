package com.vocasmart.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Mọi ca bắt buộc ở kiến trúc mục 7.1. */
class AnswerGraderTest {

	@ParameterizedTest(name = "[{index}] \"{0}\" với đáp án \"{1}\" ⇒ đúng")
	@CsvSource(delimiter = '|', textBlock = """
			# Đúng hoàn toàn
			khả thi                  | khả thi
			# Khác dấu, khác hoa thường
			kha thi                  | khả thi
			KHẢ THÌ                  | khả thi
			đường                    | Đường
			# Thừa dấu câu và khoảng trắng
			  khả   thi!!            | khả thi
			khả thi.                 | khả thi,
			# Dài hơn đáp án, phần thừa không phủ định
			rất khả thi              | khả thi
			có tính khả thi cao      | khả thi
			# "dùng được" không bị coi là phủ định dù bỏ dấu "dùng" giống "đừng"
			dùng được                | dùng
			# Ngắn hơn đáp án, đúng ngưỡng 60%
			an com                   | ăn cơm tối
			khach hang tot           | quan hệ khách hàng tốt
			# Nhiều nghĩa: khớp một nghĩa là đủ
			phối hợp                 | Cộng tác, phối hợp
			cong tac                 | Cộng tác, phối hợp
			""")
	void correct(String answer, String meaning) {
		assertThat(AnswerGrader.isCorrect(answer, meaning)).isTrue();
	}

	@ParameterizedTest(name = "[{index}] \"{0}\" với đáp án \"{1}\" ⇒ sai")
	@CsvSource(delimiter = '|', textBlock = """
			# Phần thừa có từ phủ định
			không khả thi            | khả thi
			chưa khả thi             | khả thi
			chẳng khả thi chút nào   | khả thi
			khả thi đừng             | khả thi
			# Ngắn hơn đáp án, dưới ngưỡng 60% (13/22 ký tự = 59%)
			quan he khach            | quan hệ khách hàng tốt
			# Câu trả lời 2 ký tự
			an                       | ăn cơm
			# Sai hẳn
			bất khả thi              | có thể
			hợp tác                  | Cộng tác, phối hợp
			""")
	void wrong(String answer, String meaning) {
		assertThat(AnswerGrader.isCorrect(answer, meaning)).isFalse();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "...", " , !" })
	void blankAnswerIsWrong(String answer) {
		assertThat(AnswerGrader.isCorrect(answer, "khả thi")).isFalse();
	}

	@Test
	void thresholdIsMeasuredOnNormalizedLength() {
		assertThat(VietnameseNormalizer.normalize("quan hệ khách hàng tốt")).hasSize(22);
		assertThat(VietnameseNormalizer.normalize("quan he khach")).hasSize(13);
		assertThat(VietnameseNormalizer.normalize("ăn cơm tối")).hasSize(10);
		assertThat(VietnameseNormalizer.normalize("an com")).hasSize(6);
	}

	@Test
	void normalizerLowercasesStripsAccentsPunctuationAndSpaces() {
		assertThat(VietnameseNormalizer.normalize("  Đường   phố,  Hà Nội! ")).isEqualTo("duong pho ha noi");
		assertThat(VietnameseNormalizer.accentedTokens("Đừng đi!")).containsExactly("đừng", "đi");
	}

}
