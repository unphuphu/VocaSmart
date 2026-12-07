package com.vocasmart.ai.gateway;

import java.util.List;
import java.util.Optional;

/**
 * Kết quả dịch (kiến trúc 8.5). {@code partOfSpeech} của {@link Highlight} có thể null (và có thể là chuỗi lạ, service
 * dịch chuẩn hóa). {@code usage} (rỗng nếu nhà cung cấp không báo) và {@code providerModelKey} ({@code provider/model}
 * đã trả lời, null nếu không rõ), cho nhất quán và để kiểm tra. Chi phí KHÔNG do service ghi: {@code SpringAiGateway} báo
 * {@link AiUsageListener} (Task 46 ghi {@code ai_cost_daily}), nên mỗi lần dịch chỉ ghi một lần.
 */
public record TranslationResult(String translation, List<Highlight> highlights, Optional<Usage> usage,
		String providerModelKey) {

	public TranslationResult {
		highlights = List.copyOf(highlights);
		usage = usage == null ? Optional.empty() : usage;
	}

	public TranslationResult(String translation, List<Highlight> highlights) {
		this(translation, highlights, Optional.empty(), null);
	}

	public record Highlight(String term, String meaning, String partOfSpeech) {
	}

}
