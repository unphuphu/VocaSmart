package com.vocasmart.domain.chat;

import java.util.List;
import java.util.function.Predicate;

/**
 * Cửa sổ lịch sử gửi kèm cho AI (kiến trúc 8.4, Q52): lấy các tin gần nhất và luôn bắt đầu bằng tin của người dùng,
 * vì một số API từ chối khi tin đầu sau system prompt là của AI. Hàm thuần, chỉ dùng JDK.
 */
public final class HistoryWindow {

	private HistoryWindow() {
	}

	/**
	 * Bỏ các tin không phải của người dùng ở đầu danh sách.
	 *
	 * @param oldestFirst tin gần nhất theo thứ tự cũ trước
	 * @return danh sách con (cùng thứ tự) bắt đầu bằng tin người dùng; rỗng nếu không có tin người dùng nào
	 */
	public static <T> List<T> startingWithUser(List<T> oldestFirst, Predicate<T> isUser) {
		int start = 0;
		while (start < oldestFirst.size() && !isUser.test(oldestFirst.get(start))) {
			start++;
		}
		return List.copyOf(oldestFirst.subList(start, oldestFirst.size()));
	}

}
