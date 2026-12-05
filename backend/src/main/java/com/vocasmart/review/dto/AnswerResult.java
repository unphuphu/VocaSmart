package com.vocasmart.review.dto;

import com.vocasmart.domain.review.WordStatus;

/**
 * Kết quả chấm một câu. {@code meaning} là nghĩa đúng (hiện "Sai rồi! Nghĩa của từ là: ..."). {@code wordStatus} theo
 * hộp sau khi chấm. {@code session} là trạng thái phiên sau câu này (từ tiếp theo, thống kê).
 */
public record AnswerResult(boolean correct, String meaning, String example, String exampleMeaning, int boxBefore,
		int boxAfter, WordStatus wordStatus, ReviewSessionView session) {
}
