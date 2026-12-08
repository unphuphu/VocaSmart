package com.vocasmart.domain.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * Tách các khối ẩn {@code <suggestions>}, {@code <correction>} và {@code <memo>} khỏi luồng chữ của AI (kiến trúc 8.4).
 * Nhận từng đoạn {@code delta} (có thể cắt thẻ ở bất kỳ vị trí nào, kể cả từng ký tự) và trả phần chữ an toàn để gửi
 * cho người dùng: phần đuôi có thể là đầu của một thẻ được giữ lại cho tới khi chắc chắn, và từ khi gặp thẻ mở thì
 * không trả chữ nữa tới khi gặp thẻ đóng CÙNG TÊN. Không bao giờ để một phần thẻ lọt ra ngoài. Hàm thuần có trạng thái,
 * chỉ dùng JDK, không đọc đồng hồ; không an toàn khi dùng chung giữa các thread.
 *
 * <p>Quy ước: so khớp thẻ không phân biệt hoa thường; thẻ đóng lạc (không có thẻ mở) bị bỏ; sau thẻ đóng vẫn xử lý
 * tiếp (nhiều khối đều bị ẩn); khối chưa đóng khi hết luồng và phần đầu thẻ bị cắt dở ở cuối luồng bị bỏ. Nội dung
 * bên trong khối không được phân tích ở đây ({@link Result} trả nội dung thô của từng loại khối, theo thứ tự).
 */
public final class SuggestionStreamFilter {

	/** Ba loại khối ẩn; {@code ordinal} là chỉ số trong {@link #collected}. */
	private enum Tag {

		SUGGESTIONS("suggestions"), CORRECTION("correction"), MEMO("memo");

		final String open;

		final String close;

		Tag(String name) {
			this.open = "<" + name + ">";
			this.close = "</" + name + ">";
		}

	}

	/**
	 * @param text toàn bộ chữ đã trả ra từ {@link #accept}, bỏ khoảng trắng đầu cuối (để lưu)
	 * @param blocks nội dung thô của từng khối {@code <suggestions>} đã đóng
	 * @param corrections nội dung thô của từng khối {@code <correction>} đã đóng
	 * @param memos nội dung thô của từng khối {@code <memo>} đã đóng
	 */
	public record Result(String text, List<String> blocks, List<String> corrections, List<String> memos) {
	}

	/** Khối đang mở; {@code null} khi đang ở phần chữ hiển thị. */
	private Tag current;

	private final StringBuilder pending = new StringBuilder();

	private final StringBuilder block = new StringBuilder();

	private final StringBuilder visible = new StringBuilder();

	private final List<List<String>> collected = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());

	/** Nhận một đoạn chữ và trả phần chữ có thể hiển thị ngay (có thể rỗng). */
	public String accept(String chunk) {
		if (chunk == null || chunk.isEmpty()) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		if (current != null) {
			block.append(chunk);
		}
		else {
			pending.append(chunk);
		}
		boolean progress = true;
		while (progress) {
			progress = current == null ? scanText(out) : scanBlock();
		}
		visible.append(out);
		return out.toString();
	}

	/** Kết thúc luồng: bỏ khối chưa đóng và đầu thẻ cắt dở; trả chữ đã hiển thị và các khối đã đóng. */
	public Result finish() {
		pending.setLength(0);
		block.setLength(0);
		current = null;
		return new Result(visible.toString().strip(), List.copyOf(collected.get(Tag.SUGGESTIONS.ordinal())),
				List.copyOf(collected.get(Tag.CORRECTION.ordinal())), List.copyOf(collected.get(Tag.MEMO.ordinal())));
	}

	private boolean scanText(StringBuilder out) {
		int at = -1;
		int length = 0;
		Tag opened = null;
		for (Tag tag : Tag.values()) {
			int open = indexOf(pending, tag.open);
			if (open >= 0 && (at < 0 || open < at)) {
				at = open;
				length = tag.open.length();
				opened = tag;
			}
			int close = indexOf(pending, tag.close);
			if (close >= 0 && (at < 0 || close < at)) {
				at = close;
				length = tag.close.length();
				opened = null;
			}
		}
		if (at < 0) {
			int hold = 0;
			for (Tag tag : Tag.values()) {
				hold = Math.max(hold, Math.max(prefixSuffixLength(pending, tag.open), prefixSuffixLength(pending, tag.close)));
			}
			out.append(pending, 0, pending.length() - hold);
			pending.delete(0, pending.length() - hold);
			return false;
		}
		out.append(pending, 0, at);
		String rest = pending.substring(at + length);
		pending.setLength(0);
		if (opened != null) {
			current = opened;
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
		int close = indexOf(block, current.close);
		if (close < 0) {
			return false;
		}
		collected.get(current.ordinal()).add(block.substring(0, close));
		String rest = block.substring(close + current.close.length());
		block.setLength(0);
		pending.setLength(0);
		pending.append(rest);
		current = null;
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
