package com.vocasmart.ai.gateway;

import java.util.List;

/** Kết quả mở đầu hội thoại (kiến trúc 8.4): nhân vật, chủ đề, lời chào và 3 gợi ý trả lời. */
public record ConversationOpening(String characterName, String topicEn, String topicVi, String greeting,
		List<Suggestion> suggestions) {

	public ConversationOpening {
		suggestions = List.copyOf(suggestions);
	}

}
