package com.vocasmart.ai.gateway;

import java.util.Optional;

import com.vocasmart.common.error.ApiException;

/** Nhận kết quả stream chat (kiến trúc 8.1). */
public interface ChatStreamListener {

	void onDelta(String text);

	/** Kết thúc thành công. */
	void onComplete(ChatCompletion completion);

	/** Lỗi trước hoặc giữa stream; {@code error.code()} là mã {@code AI_*}. */
	void onError(ApiException error);

	/**
	 * Toàn văn câu trả lời (gồm khối {@code <suggestions>} chưa tách), token đã dùng (rỗng nếu nhà cung cấp không
	 * báo) và khóa {@code provider/model} đã trả lời, để ghi chi phí.
	 */
	record ChatCompletion(String fullText, Optional<Usage> usage, String providerModelKey) {
	}

}
