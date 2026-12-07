package com.vocasmart.ai.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;

/**
 * Nạp prompt từ {@code resources/prompts/} (kiến trúc 8.1) và thay {@code {{tên}}}. Chỉ nhận các biến bối cảnh
 * (chủ đề, tên nhân vật, chiều dịch); không có chỗ cho {@code username}, {@code displayName}, {@code userId} (mục 8.7).
 */
public final class PromptTemplates {

	public static final String TRANSLATION = "translation";

	public static final String CONVERSATION_OPENING = "conversation-opening";

	public static final String CHAT_SYSTEM = "chat-system";

	private PromptTemplates() {
	}

	public static String render(String name, Map<String, String> variables) {
		String text = load(name);
		for (Map.Entry<String, String> variable : variables.entrySet()) {
			text = text.replace("{{" + variable.getKey() + "}}", variable.getValue());
		}
		if (text.contains("{{")) {
			throw new IllegalArgumentException("Prompt '" + name + "' còn biến chưa thay");
		}
		return text;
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
