package com.vocasmart.ai;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

/**
 * Hạn mức AI theo ngày của người dùng (kiến trúc mục 6.3): mọi method lọc theo {@code userId}. Chỉ đọc; tăng bộ đếm
 * bằng upsert nguyên tử sẽ thêm ở Task 46.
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

}
