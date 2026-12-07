package com.vocasmart.domain.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * Tách khối {@code <suggestions>...</suggestions>} khỏi luồng chữ của AI (kiến trúc 8.4). Nhận từng đoạn {@code delta}
 * (có thể cắt thẻ ở bất kỳ vị trí nào, kể cả từng ký tự) và trả phần chữ an toàn để gửi cho người dùng: phần đuôi có
 * thể là đầu của một thẻ được giữ lại cho tới khi chắc chắn, và từ khi gặp thẻ mở thì không trả chữ nữa tới khi thẻ
 * đóng. Không bao giờ để một phần thẻ lọt ra ngoài. Hàm thuần có trạng thái, chỉ dùng JDK, không đọc đồng hồ;
 * không an toàn khi dùng chung giữa các thread.
 *
 * <p>Quy ước: so khớp thẻ không phân biệt hoa thường; thẻ đóng lạc (không có thẻ mở) bị bỏ; sau thẻ đóng vẫn xử lý
 * tiếp (nhiều khối đều bị ẩn); khối chưa đóng khi hết luồng và phần đầu thẻ bị cắt dở ở cuối luồng bị bỏ. JSON bên
 * trong khối không được phân tích ở đây ({@link Result#blocks()} trả nội dung thô, theo thứ tự).
 */
public final class SuggestionStreamFilter {

	static final String OPEN = "<suggestions>";

	static final String CLOSE = "</suggestions>";

	private enum State {

		TEXT, BLOCK

	}

	/**
	 * @param text toàn bộ chữ đã trả ra từ {@link #accept}, bỏ khoảng trắng đầu cuối (để lưu)
	 * @param blocks nội dung thô của từng khối {@code <suggestions>} đã đóng
	 */
	public record Result(String text, List<String> blocks) {
	}

	private State state = State.TEXT;

	private final StringBuilder pending = new StringBuilder();

	private final StringBuilder block = new StringBuilder();

	private final StringBuilder visible = new StringBuilder();

	private final List<String> blocks = new ArrayList<>();

	/** Nhận một đoạn chữ và trả phần chữ có thể hiển thị ngay (có thể rỗng). */
	public String accept(String chunk) {
		if (chunk == null || chunk.isEmpty()) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		if (state == State.BLOCK) {
			block.append(chunk);
		}
		else {
			pending.append(chunk);
		}
		boolean progress = true;
		while (progress) {
			progress = state == State.TEXT ? scanText(out) : scanBlock();
		}
		visible.append(out);
		return out.toString();
	}

	/** Kết thúc luồng: bỏ khối chưa đóng và đầu thẻ cắt dở; trả chữ đã hiển thị và các khối đã đóng. */
	public Result finish() {
		pending.setLength(0);
		block.setLength(0);
		state = State.TEXT;
		return new Result(visible.toString().strip(), List.copyOf(blocks));
	}

	private boolean scanText(StringBuilder out) {
		int open = indexOf(pending, OPEN);
		int close = indexOf(pending, CLOSE);
		if (open < 0 && close < 0) {
			int hold = Math.max(prefixSuffixLength(pending, OPEN), prefixSuffixLength(pending, CLOSE));
			out.append(pending, 0, pending.length() - hold);
			pending.delete(0, pending.length() - hold);
			return false;
		}
		boolean openFirst = open >= 0 && (close < 0 || open < close);
		int at = openFirst ? open : close;
		int length = openFirst ? OPEN.length() : CLOSE.length();
		out.append(pending, 0, at);
		String rest = pending.substring(at + length);
		pending.setLength(0);
		if (openFirst) {
			state = State.BLOCK;
			block.setLength(0);
			block.append(rest);
		}
		else {
			// Thẻ đóng lạc: bỏ qua, xử lý tiếp phần còn lại.
			pending.append(rest);
		}
		return true;
	}

	private boolean scanBlock() {
		int close = indexOf(block, CLOSE);
		if (close < 0) {
			return false;
		}
		blocks.add(block.substring(0, close));
		String rest = block.substring(close + CLOSE.length());
		block.setLength(0);
		pending.setLength(0);
		pending.append(rest);
		state = State.TEXT;
		return true;
	}

	/** Độ dài lớn nhất của đoạn cuối {@code text} là đầu thật sự (ngắn hơn) của {@code tag}. */
	private static int prefixSuffixLength(CharSequence text, String tag) {
		int max = Math.min(text.length(), tag.length() - 1);
		for (int length = max; length > 0; length--) {
			if (regionMatches(text, text.length() - length, tag, length)) {
				return length;
			}
		}
		return 0;
	}

	private static int indexOf(CharSequence text, String tag) {
		for (int i = 0; i + tag.length() <= text.length(); i++) {
			if (regionMatches(text, i, tag, tag.length())) {
				return i;
			}
		}
		return -1;
	}

	/** So khớp {@code length} ký tự đầu của {@code tag} (đã viết thường) với {@code text} từ {@code start}. */
	private static boolean regionMatches(CharSequence text, int start, String tag, int length) {
		for (int i = 0; i < length; i++) {
			if (Character.toLowerCase(text.charAt(start + i)) != tag.charAt(i)) {
				return false;
			}
		}
		return true;
	}

}
