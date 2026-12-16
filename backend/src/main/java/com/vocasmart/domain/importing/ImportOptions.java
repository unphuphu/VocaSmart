package com.vocasmart.domain.importing;

/**
 * Tùy chọn người học chọn ở bước xem trước, phần ảnh hưởng tới kiểm tra.
 *
 * @param stripMeaningParentheses bỏ phần trong ngoặc ở nghĩa (mặc định bật) vì nó làm {@code AnswerGrader} chấm sai
 */
public record ImportOptions(boolean stripMeaningParentheses) {

	public static ImportOptions defaults() {
		return new ImportOptions(true);
	}

}
