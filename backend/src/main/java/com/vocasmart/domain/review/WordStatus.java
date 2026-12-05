package com.vocasmart.domain.review;

/** Trạng thái từ suy ra từ hộp (kiến trúc mục 4.5): hộp 0 chưa nhớ, 1–2 cần ôn, 3–5 đã thuộc. */
public enum WordStatus {

	NOT_REMEMBERED, NEEDS_REVIEW, MASTERED;

	public static WordStatus of(int box) {
		if (box <= 0) {
			return NOT_REMEMBERED;
		}
		return box < 3 ? NEEDS_REVIEW : MASTERED;
	}

	/** Huy hiệu ở danh sách từ chỉ có hai mức: hộp 0–2 "Cần ôn", hộp 3–5 "Đã thuộc". */
	public static boolean isMastered(int box) {
		return of(box) == MASTERED;
	}

}
