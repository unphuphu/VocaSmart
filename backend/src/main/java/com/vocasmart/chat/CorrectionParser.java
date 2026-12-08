package com.vocasmart.chat;

import java.util.List;
import java.util.Locale;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.vocasmart.chat.dto.CorrectionResponse;

/**
 * Đọc khối {@code <correction>} (Q57) và khối {@code <memo>} (Q58) do AI viết trong câu trả lời chat. Mọi dữ liệu hỏng
 * đều cho {@code null} (không lỗi): câu trả lời vẫn được lưu như khi không có khối.
 */
final class CorrectionParser {

	static final int MAX_CORRECTED = 600;

	static final int MAX_EXPLANATION = 300;

	static final int MAX_MEMO = 1000;

	private CorrectionParser() {
	}

	/**
	 * Khối đầu tiên hợp lệ thành lời sửa câu. Bỏ khi thiếu {@code corrected}, quá dài, hoặc câu sửa chỉ khác câu gốc ở
	 * hoa thường, khoảng trắng hay dấu câu cuối (không phải lỗi thật).
	 */
	static CorrectionResponse parse(JsonMapper json, List<String> blocks, String original) {
		for (String block : blocks) {
			CorrectionResponse parsed = parseBlock(json, block, original);
			if (parsed != null) {
				return parsed;
			}
		}
		return null;
	}

	/** Khối {@code <memo>} cuối cùng không rỗng, cắt còn {@link #MAX_MEMO} ký tự; {@code null} nếu không có. */
	static String memo(List<String> blocks) {
		for (int i = blocks.size() - 1; i >= 0; i--) {
			String value = blocks.get(i).strip().replaceAll("\\s+", " ");
			if (!value.isEmpty()) {
				return value.length() > MAX_MEMO ? value.substring(0, MAX_MEMO).strip() : value;
			}
		}
		return null;
	}

	private static CorrectionResponse parseBlock(JsonMapper json, String block, String original) {
		JsonNode root;
		try {
			root = json.readTree(block.strip());
		}
		catch (JacksonException ex) {
			return null;
		}
		if (root == null || !root.isObject()) {
			return null;
		}
		String corrected = text(root.get("corrected"), MAX_CORRECTED);
		if (corrected == null || normalize(corrected).equals(normalize(original))) {
			return null;
		}
		String explanation = text(root.get("explanation"), MAX_EXPLANATION);
		return new CorrectionResponse(corrected, explanation == null ? "" : explanation);
	}

	private static String text(JsonNode node, int max) {
		if (node == null || !node.isString()) {
			return null;
		}
		String value = node.asString().strip();
		return value.isEmpty() || value.length() > max ? null : value;
	}

	/** Bỏ khác biệt không phải lỗi: hoa thường, khoảng trắng, dấu câu cuối câu. */
	static String normalize(String sentence) {
		return sentence.strip()
			.toLowerCase(Locale.ROOT)
			.replace('’', '\'')
			.replaceAll("\\s+", " ")
			.replaceAll("[\\s.!?,;:]+$", "");
	}

}
