package com.vocasmart.ai.usage;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vocasmart.ai.AiUsageDailyRepository;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.common.time.UserTimeService;

/**
 * Hạn mức AI theo người dùng mỗi ngày (kiến trúc mục 8.3, Q31).
 *
 * <p>Quy ước tính lượt, do các API gọi ở Task 47/49/50 tuân theo: mỗi tin nhắn chat gửi đi = 1 lượt {@link
 * AiQuotaKind#CHAT}; tạo hội thoại = 1 lượt chat; mỗi lần dịch = 1 lượt {@link AiQuotaKind#TRANSLATE}. Gọi
 * {@link #acquire} trước khi gọi AI; AI lỗi hoặc hết mọi nhà cung cấp thì gọi {@link #refund} với vé nhận được.
 *
 * <p>Mỗi phương thức là một transaction ngắn riêng (một câu SQL), không giữ kết nối trong lúc gọi AI hoặc stream
 * (pool prod chỉ 5). Vì vậy không gọi các phương thức này từ trong một transaction dài. Chống vượt trần khi đồng
 * thời nhờ một câu {@code INSERT ... ON CONFLICT DO UPDATE ... WHERE count < hạn mức}: Postgres khóa dòng và kiểm
 * tra lại điều kiện trên phiên bản mới nhất, nên số lượt thành công không bao giờ quá hạn mức.
 */
@Service
public class AiQuotaService {

	private final AiUsageDailyRepository repository;

	private final UserTimeService userTime;

	private final AiQuotaProperties properties;

	public AiQuotaService(AiUsageDailyRepository repository, UserTimeService userTime, AiQuotaProperties properties) {
		this.repository = repository;
		this.userTime = userTime;
		this.properties = properties;
	}

	/**
	 * Giữ một lượt cho ngày hiện tại theo múi giờ {@code zone} của người dùng.
	 *
	 * @throws ApiException {@code 429 AI_QUOTA_EXCEEDED} khi đã đủ hạn mức
	 */
	@Transactional
	public AiQuotaTicket acquire(UUID userId, ZoneId zone, AiQuotaKind kind) {
		LocalDate day = userTime.today(zone);
		int limit = properties.limit(kind);
		Optional<Integer> used = kind == AiQuotaKind.CHAT ? repository.incrementChat(userId, day, limit)
				: repository.incrementTranslate(userId, day, limit);
		return new AiQuotaTicket(userId, day, kind,
				used.orElseThrow(() -> new ApiException(ErrorCode.AI_QUOTA_EXCEEDED)), limit);
	}

	/** Hoàn lại lượt đã giữ (trừ 1, không xuống dưới 0) khi AI lỗi hoặc hết mọi nhà cung cấp. */
	@Transactional
	public void refund(AiQuotaTicket ticket) {
		if (ticket.kind() == AiQuotaKind.CHAT) {
			repository.refundChat(ticket.userId(), ticket.day());
		}
		else {
			repository.refundTranslate(ticket.userId(), ticket.day());
		}
	}

}
