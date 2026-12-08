package com.vocasmart.ai.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.io.ClassPathResource;

/**
 * Nạp prompt từ {@code resources/prompts/} (kiến trúc 8.1) và thay {@code {{tên}}}. Chỉ nhận các biến bối cảnh
 * (chủ đề, tên nhân vật, chiều dịch); không có chỗ cho {@code username}, {@code displayName}, {@code userId} (mục 8.7).
 */
public final class PromptTemplates {

	public static final String TRANSLATION = "translation";

	public static final String CONVERSATION_OPENING = "conversation-opening";

	public static final String CHAT_SYSTEM = "chat-system";

	private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-z_]+)}}");

	private PromptTemplates() {
	}

	/**
	 * Thay mọi {@code {{tên}}} của mẫu trong MỘT lượt: giá trị (có thể là chữ do AI viết, như lời chào hay ghi nhớ hội
	 * thoại) không bao giờ bị thay tiếp, kể cả khi chứa {@code {{...}}}.
	 *
	 * @throws IllegalArgumentException mẫu còn biến không có trong {@code variables}
	 */
	public static String render(String name, Map<String, String> variables) {
		Matcher matcher = PLACEHOLDER.matcher(load(name));
		StringBuilder out = new StringBuilder();
		while (matcher.find()) {
			String value = variables.get(matcher.group(1));
			if (value == null) {
				throw new IllegalArgumentException("Prompt '" + name + "' còn biến chưa thay");
			}
			matcher.appendReplacement(out, Matcher.quoteReplacement(value));
		}
		matcher.appendTail(out);
		return out.toString();
	}

	private static String load(String name) {
		try (var in = new ClassPathResource("prompts/" + name + ".txt").getInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Không đọc được prompt '" + name + "'", ex);
		}
	}

}
