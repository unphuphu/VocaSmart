package com.vocasmart.it;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.ChatContext;
import com.vocasmart.ai.gateway.ChatStreamListener;
import com.vocasmart.ai.gateway.ChatStreamListener.ChatCompletion;
import com.vocasmart.ai.gateway.ConversationOpening;
import com.vocasmart.ai.gateway.Direction;
import com.vocasmart.ai.gateway.FakeAiGateway;
import com.vocasmart.ai.gateway.TranslationResult;
import com.vocasmart.ai.gateway.Usage;

/**
 * Cổng AI của test chat stream: mở đầu và dịch như {@link FakeAiGateway}; {@code streamChat} chạy kịch bản
 * {@link #behavior} (mặc định: trả từng ký tự của {@link #ANSWER} kèm khối gợi ý rồi {@code onComplete}) và ghi lại mọi
 * {@link ChatContext} nhận được.
 */
final class ScriptedChatGateway implements AiGateway {

	static final String ANSWER = "That sounds great! What do you do?";

	static final String SUGGESTIONS = "[{\"en\":\"I read books.\",\"vi\":\"Tôi đọc sách.\"},"
			+ "{\"en\":\"I go hiking.\",\"vi\":\"Tôi đi leo núi.\"},{\"en\":\"I rest.\",\"vi\":\"Tôi nghỉ ngơi.\"}]";

	static final String MODEL_KEY = "fake/fake-1";

	private final FakeAiGateway delegate = new FakeAiGateway();

	final List<ChatContext> contexts = new CopyOnWriteArrayList<>();

	volatile BiConsumer<ChatContext, ChatStreamListener> behavior = ScriptedChatGateway::charByChar;

	void reset() {
		contexts.clear();
		behavior = ScriptedChatGateway::charByChar;
	}

	@Override
	public ConversationOpening openConversation(String topicInput) {
		return delegate.openConversation(topicInput);
	}

	@Override
	public TranslationResult translate(String text, Direction direction) {
		return delegate.translate(text, direction);
	}

	@Override
	public void streamChat(ChatContext context, ChatStreamListener listener) {
		contexts.add(context);
		behavior.accept(context, listener);
	}

	/** {@link #ANSWER}, xuống dòng rồi khối gợi ý, mỗi ký tự một {@code delta}. */
	static void charByChar(ChatContext context, ChatStreamListener listener) {
		String full = ANSWER + "\n<suggestions>" + SUGGESTIONS + "</suggestions>";
		full.chars().forEach(c -> listener.onDelta(String.valueOf((char) c)));
		listener.onComplete(new ChatCompletion(full, Optional.of(new Usage(10, 20)), MODEL_KEY));
	}

}
