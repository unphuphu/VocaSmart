package com.vocasmart.ai;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

/**
 * Hạn mức AI theo ngày của người dùng (kiến trúc mục 6.3): mọi method lọc theo {@code userId}. Tăng bộ đếm bằng một
 * câu upsert nguyên tử có điều kiện {@code count < limit} (Task 46, dùng qua {@code AiQuotaService}).
 */
public interface AiUsageDailyRepository extends UserOwnedRepository<AiUsageDaily, AiUsageDaily.Key> {

	/**
	 * Khóa chính là khóa kép ({@code @IdClass}, không có thuộc tính {@code id}) nên Spring Data không tự sinh được
	 * truy vấn; khai báo tường minh và vẫn ép {@code userId} khớp chủ sở hữu.
	 */
	@Override
	@Query("""
			select u from AiUsageDaily u
			where u.userId = :#{#id.userId} and u.day = :#{#id.day} and u.userId = :userId
			""")
	Optional<AiUsageDaily> findByIdAndUserId(@Param("id") AiUsageDaily.Key id, @Param("userId") UUID userId);

	Optional<AiUsageDaily> findByUserIdAndDay(UUID userId, LocalDate day);

	/**
	 * Tăng {@code chat_count} thêm 1 nếu còn dưới {@code limit}, tạo dòng ngày nếu chưa có. Trả số lượt sau khi tăng;
	 * rỗng khi đã đủ hạn mức. {@code limit} phải &gt;= 1 (dòng mới luôn bắt đầu ở 1).
	 */
	@Query(nativeQuery = true, value = """
			insert into ai_usage_daily (user_id, day, chat_count, translate_count)
			values (:userId, :day, 1, 0)
			on conflict (user_id, day) do update set chat_count = ai_usage_daily.chat_count + 1
			where ai_usage_daily.chat_count < :limit
			returning chat_count
			""")
	Optional<Integer> incrementChat(@Param("userId") UUID userId, @Param("day") LocalDate day,
			@Param("limit") int limit);

	/** Như {@link #incrementChat} cho {@code translate_count}. */
	@Query(nativeQuery = true, value = """
			insert into ai_usage_daily (user_id, day, chat_count, translate_count)
			values (:userId, :day, 0, 1)
			on conflict (user_id, day) do update set translate_count = ai_usage_daily.translate_count + 1
			where ai_usage_daily.translate_count < :limit
			returning translate_count
			""")
	Optional<Integer> incrementTranslate(@Param("userId") UUID userId, @Param("day") LocalDate day,
			@Param("limit") int limit);

	/** Hoàn 1 lượt chat, không xuống dưới 0. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(nativeQuery = true, value = """
			update ai_usage_daily set chat_count = chat_count - 1
			where user_id = :userId and day = :day and chat_count > 0
			""")
	int refundChat(@Param("userId") UUID userId, @Param("day") LocalDate day);

	/** Hoàn 1 lượt dịch, không xuống dưới 0. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(nativeQuery = true, value = """
			update ai_usage_daily set translate_count = translate_count - 1
			where user_id = :userId and day = :day and translate_count > 0
			""")
	int refundTranslate(@Param("userId") UUID userId, @Param("day") LocalDate day);

}
