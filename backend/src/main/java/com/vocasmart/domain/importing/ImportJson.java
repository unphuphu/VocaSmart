package com.vocasmart.domain.importing;

import java.util.Optional;

/** Tách phần JSON khỏi chữ Mistral bọc quanh nó (kiến trúc mục 7.8). Hàm thuần, chỉ dùng JDK. */
public final class ImportJson {

	private static final String FENCE = "```";

	private ImportJson() {
	}

	/**
	 * Bỏ khối {@code ```json … ```} (nếu có) và mọi chữ ngoài cặp {@code { … }} ngoài cùng: từ dấu {@code {} đầu tiên
	 * tới dấu {@code }} cuối cùng. Không kiểm tra JSON có hợp lệ không; việc đó là của bộ parse.
	 * @return phần JSON, hoặc rỗng khi không có cặp ngoặc nhọn nào
	 */
	public static Optional<String> extract(String content) {
		if (content == null) {
			return Optional.empty();
		}
		String text = content;
		int fence = text.indexOf(FENCE);
		if (fence >= 0) {
			int bodyStart = text.indexOf('\n', fence);
			int close = bodyStart < 0 ? -1 : text.indexOf(FENCE, bodyStart);
			if (bodyStart >= 0 && close > bodyStart) {
				text = text.substring(bodyStart + 1, close);
			}
		}
		int open = text.indexOf('{');
		int end = text.lastIndexOf('}');
		if (open < 0 || end < open) {
			return Optional.empty();
		}
		return Optional.of(text.substring(open, end + 1));
	}

}
