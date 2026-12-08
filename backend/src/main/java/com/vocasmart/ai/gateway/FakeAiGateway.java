package com.vocasmart.ai.gateway;

import java.util.List;
import java.util.Optional;

import com.vocasmart.ai.gateway.ChatStreamListener.ChatCompletion;
import com.vocasmart.ai.gateway.TranslationResult.Highlight;

/**
 * Cổng AI giả: trả lời mẫu cố định, không gọi mạng (nhà cung cấp {@code fake}, kiến trúc 8.2). Dùng cho test, dev
 * không có key và Playwright. Kết quả không phụ thuộc đầu vào để e2e ổn định, trừ khối sửa câu (Q57): chỉ có khi tin
 * của người học chứa từ sai {@value #FAKE_MISTAKE}, sửa thành {@code went}. Không ghi log nội dung.
 */
public class FakeAiGateway implements AiGateway {

	public static final String FAKE_MODEL_KEY = "fake/fake-1";

	static final List<String> STREAM_CHUNKS = List.of("That sounds great! ", "What do you usually do ", "on weekends?");

	static final String SUGGESTIONS_BLOCK = "<suggestions>[{\"en\":\"I like reading books.\",\"vi\":\"Tôi thích đọc sách.\"},"
			+ "{\"en\":\"I often go hiking.\",\"vi\":\"Tôi hay đi leo núi.\"},"
			+ "{\"en\":\"I mostly rest at home.\",\"vi\":\"Tôi chủ yếu nghỉ ngơi ở nhà.\"}]</suggestions>";

	/** Từ sai mà cổng giả "sửa" (Q57), để dev và e2e thấy được ô sửa lỗi. */
	public static final String FAKE_MISTAKE = "goed";

	static final String MEMO_BLOCK = "<memo>The learner is chatting with Emma about daily life.</memo>";

	@Override
	public ConversationOpening openConversation(String topicInput) {
		return new ConversationOpening("Emma", "Daily life", "Cuộc sống hằng ngày",
				"Hi! I'm Emma. Let's talk about your daily life. How was your day?",
				List.of(new Suggestion("It was busy.", "Hôm nay bận rộn."),
						new Suggestion("It was relaxing.", "Hôm nay thư giãn."),
						new Suggestion("It was quite boring.", "Hôm nay khá chán.")));
	}

	@Override
	public TranslationResult translate(String text, Direction direction) {
		return switch (direction) {
			case EN_TO_VI -> new TranslationResult("Đây là bản dịch mẫu.",
					List.of(new Highlight("sample", "mẫu", "noun")), Optional.of(new Usage(0, 0)), FAKE_MODEL_KEY);
			case VI_TO_EN -> new TranslationResult("This is a sample translation.",
					List.of(new Highlight("sample", "mẫu", "noun")), Optional.of(new Usage(0, 0)), FAKE_MODEL_KEY);
		};
	}

	@Override
	public void streamChat(ChatContext context, ChatStreamListener listener) {
		StringBuilder full = new StringBuilder();
		for (String chunk : STREAM_CHUNKS) {
			full.append(chunk);
			listener.onDelta(chunk);
		}
		// Gateway thật cũng trả các khối ẩn trong cùng luồng; service chịu trách nhiệm tách và giấu chúng.
		String message = context.userMessage();
		if (message.matches("(?is).*\\b" + FAKE_MISTAKE + "\\b.*")) {
			String corrected = message.replaceAll("(?i)\\b" + FAKE_MISTAKE + "\\b", "went").replaceAll("\\s+", " ");
			String block = "\n<correction>{\"corrected\":\"" + corrected.replace("\\", "\\\\").replace("\"", "\\\"")
					+ "\",\"explanation\":\"Quá khứ của go là went, không phải goed.\"}</correction>";
			full.append(block);
			listener.onDelta(block);
		}
		String hidden = "\n" + MEMO_BLOCK + "\n" + SUGGESTIONS_BLOCK;
		full.append(hidden);
		listener.onDelta(hidden);
		listener.onComplete(new ChatCompletion(full.toString(), Optional.of(new Usage(0, 0)), FAKE_MODEL_KEY));
	}

}
