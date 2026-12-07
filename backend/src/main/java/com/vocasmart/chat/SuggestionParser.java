package com.vocasmart.chat;

import java.util.ArrayList;
import java.util.List;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.vocasmart.chat.dto.SuggestionResponse;

/**
 * Đọc nội dung thô của khối {@code <suggestions>} thành tối đa 3 gợi ý (kiến trúc 8.4). JSON hỏng hoặc không phải mảng
 * thì không có gợi ý (không lỗi); phần tử thiếu {@code en}/{@code vi}, không phải chuỗi hoặc quá dài bị bỏ. Khối đầu
 * tiên cho ra ít nhất một gợi ý hợp lệ được dùng.
 */
final class SuggestionParser {

	static final int MAX_SUGGESTIONS = 3;

	private static final int MAX_LENGTH = 200;

	private SuggestionParser() {
	}

	static List<SuggestionResponse> parse(JsonMapper json, List<String> blocks) {
		for (String block : blocks) {
			List<SuggestionResponse> parsed = parseBlock(json, block);
			if (!parsed.isEmpty()) {
				return parsed;
			}
		}
		return List.of();
	}

	private static List<SuggestionResponse> parseBlock(JsonMapper json, String block) {
		JsonNode root;
		try {
			root = json.readTree(block.strip());
		}
		catch (JacksonException ex) {
			return List.of();
		}
		if (root == null || !root.isArray()) {
			return List.of();
		}
		List<SuggestionResponse> result = new ArrayList<>();
		for (JsonNode item : root) {
			if (result.size() == MAX_SUGGESTIONS) {
				break;
			}
			String en = text(item.get("en"));
			String vi = text(item.get("vi"));
			if (en != null && vi != null) {
				result.add(new SuggestionResponse(en, vi));
			}
		}
		return List.copyOf(result);
	}

	private static String text(JsonNode node) {
		if (node == null || !node.isString()) {
			return null;
		}
		String value = node.asString().strip();
		return value.isEmpty() || value.length() > MAX_LENGTH ? null : value;
	}

}
