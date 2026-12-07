package com.vocasmart.translation;

import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.TranslationResult;
import com.vocasmart.ai.usage.AiCostGuard;
import com.vocasmart.ai.usage.AiQuotaKind;
import com.vocasmart.ai.usage.AiQuotaService;
import com.vocasmart.ai.usage.AiQuotaTicket;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.translation.dto.TranslationRequest;
import com.vocasmart.translation.dto.TranslationResponse;
import com.vocasmart.translation.dto.TranslationResponse.Highlight;
import com.vocasmart.user.AppUser;
import com.vocasmart.user.AppUserRepository;
import com.vocasmart.vocabulary.PartOfSpeech;

/**
 * Dịch hai chiều (PRD 4.7, kiến trúc 5.5 và 8.5). Cố ý không có {@code @Transactional}: mỗi bước (đọc múi giờ, kiểm
 * trần chi phí, giữ lượt, ghi chi phí, hoàn lượt) là một transaction ngắn riêng, còn lời gọi AI chạy ngoài mọi
 * transaction để không giữ kết nối DB (pool prod chỉ 5). Chỉ {@code text} và chiều dịch được gửi tới AI; không gửi
 * {@code userId}, tên đăng nhập hay tên hiển thị. Không log nội dung người dùng.
 */
@Service
public class TranslationService {

	/** Số từ nổi bật tối đa trả về; phần dư bị cắt. */
	static final int MAX_HIGHLIGHTS = 10;

	static final int MAX_TERM_LENGTH = 100;

	static final int MAX_MEANING_LENGTH = 200;

	private final ObjectProvider<AiGateway> gateway;

	private final AiQuotaService quota;

	private final AiCostGuard costGuard;

	private final AppUserRepository users;

	public TranslationService(ObjectProvider<AiGateway> gateway, AiQuotaService quota, AiCostGuard costGuard,
			AppUserRepository users) {
		this.gateway = gateway;
		this.quota = quota;
		this.costGuard = costGuard;
		this.users = users;
	}

	public TranslationResponse translate(UUID userId, TranslationRequest request) {
		// Không có cổng AI (không cấu hình nhà cung cấp) ⇒ coi như AI tắt.
		AiGateway ai = gateway.getIfAvailable();
		if (ai == null) {
			throw new ApiException(ErrorCode.AI_DISABLED);
		}
		costGuard.checkAvailable();
		ZoneId zone = users.findById(userId).map(AppUser::zone).orElseThrow(ApiException::notFound);
		AiQuotaTicket ticket = quota.acquire(userId, zone, AiQuotaKind.TRANSLATE);

		TranslationResult result;
		try {
			result = ai.translate(request.text().strip(), request.direction().toGateway());
		}
		catch (ApiException ex) {
			quota.refund(ticket);
			throw ex;
		}
		catch (RuntimeException ex) {
			quota.refund(ticket);
			throw new ApiException(ErrorCode.AI_UNAVAILABLE);
		}
		if (result == null || result.translation() == null || result.translation().isBlank()) {
			quota.refund(ticket);
			throw new ApiException(ErrorCode.AI_UNAVAILABLE);
		}
		recordCost(result);
		return new TranslationResponse(result.translation().strip(), normalize(result.highlights()),
				ticket.remaining());
	}

	/** Ghi chi phí khi nhà cung cấp báo token; lỗi ghi sổ không được làm hỏng bản dịch đã có. */
	private void recordCost(TranslationResult result) {
		String key = result.providerModelKey();
		if (key == null || result.usage().isEmpty()) {
			return;
		}
		int slash = key.indexOf('/');
		if (slash <= 0 || slash == key.length() - 1) {
			return;
		}
		try {
			costGuard.record(key.substring(0, slash), key.substring(slash + 1), result.usage().get());
		}
		catch (RuntimeException ex) {
			// Bản dịch đã thành công; bỏ qua lỗi ghi chi phí (không log nội dung người dùng).
		}
	}

	static List<Highlight> normalize(List<TranslationResult.Highlight> highlights) {
		return highlights.stream()
			.filter(h -> h != null && h.term() != null && h.meaning() != null && !h.term().isBlank()
					&& !h.meaning().isBlank())
			.limit(MAX_HIGHLIGHTS)
			.map(h -> new Highlight(truncate(h.term().strip(), MAX_TERM_LENGTH),
					truncate(h.meaning().strip(), MAX_MEANING_LENGTH), partOfSpeech(h.partOfSpeech())))
			.toList();
	}

	/** Từ loại ngoài 6 giá trị hợp lệ (ví dụ "verb phrase") ⇒ null, không phải lỗi (kiến trúc 8.5). */
	static String partOfSpeech(String raw) {
		if (raw == null) {
			return null;
		}
		String normalized = raw.strip().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
		for (PartOfSpeech value : PartOfSpeech.values()) {
			if (value.name().equals(normalized)) {
				return value.name();
			}
		}
		return null;
	}

	private static String truncate(String value, int max) {
		return value.length() <= max ? value : value.substring(0, max);
	}

}
