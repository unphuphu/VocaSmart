package com.vocasmart.ai.usage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.vocasmart.ai.gateway.AiUsageListener;
import com.vocasmart.ai.gateway.Usage;

/**
 * Nơi DUY NHẤT ghi chi phí của lời gọi AI không stream (dịch, mở đầu hội thoại): {@code SpringAiGateway} gọi
 * {@link #onUsage} sau mỗi lần thành công, listener ghi vào {@code ai_cost_daily} qua {@link AiCostGuard}. Service
 * không tự ghi (tránh ghi trùng). Chat stream ghi bằng {@code ChatCompletion.usage} ở service chat (Task 50).
 * Lỗi ghi sổ không được làm hỏng kết quả AI đã có.
 */
@Component
public class AiCostRecordingListener implements AiUsageListener {

	private static final Logger log = LoggerFactory.getLogger(AiCostRecordingListener.class);

	private final AiCostGuard costGuard;

	public AiCostRecordingListener(AiCostGuard costGuard) {
		this.costGuard = costGuard;
	}

	@Override
	public void onUsage(String providerModelKey, Usage usage) {
		if (providerModelKey == null || usage == null) {
			return;
		}
		int slash = providerModelKey.indexOf('/');
		if (slash <= 0 || slash == providerModelKey.length() - 1) {
			return;
		}
		try {
			costGuard.record(providerModelKey.substring(0, slash), providerModelKey.substring(slash + 1), usage);
		}
		catch (RuntimeException ex) {
			// Không log nội dung người dùng; chỉ khóa provider/model.
			log.warn("Không ghi được chi phí AI cho {}", providerModelKey);
		}
	}

}
