package com.vocasmart.ai;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Chi phí AI toàn hệ thống theo ngày UTC (không có dữ liệu người dùng nên không dùng {@code UserOwnedRepository}). */
public interface AiCostDailyRepository extends Repository<AiCostDaily, AiCostDaily.Key> {

	List<AiCostDaily> findByDayOrderByProviderAscModelAsc(LocalDate day);

	/** Tổng chi phí ước tính của mọi nhà cung cấp trong ngày, để so với trần (kiến trúc mục 8.3). */
	@Query("select coalesce(sum(c.estimatedCostUsd), 0) from AiCostDaily c where c.day = :day")
	BigDecimal sumEstimatedCostUsd(@Param("day") LocalDate day);

	/** Cộng dồn token và chi phí vào dòng {@code (day, provider, model)}, tạo mới nếu chưa có (Task 46). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(nativeQuery = true, value = """
			insert into ai_cost_daily (day, provider, model, input_tokens, output_tokens, estimated_cost_usd)
			values (:day, :provider, :model, :inputTokens, :outputTokens, :cost)
			on conflict (day, provider, model) do update set
				input_tokens = ai_cost_daily.input_tokens + excluded.input_tokens,
				output_tokens = ai_cost_daily.output_tokens + excluded.output_tokens,
				estimated_cost_usd = ai_cost_daily.estimated_cost_usd + excluded.estimated_cost_usd
			""")
	void addUsage(@Param("day") LocalDate day, @Param("provider") String provider, @Param("model") String model,
			@Param("inputTokens") long inputTokens, @Param("outputTokens") long outputTokens,
			@Param("cost") BigDecimal cost);

}
