package com.vocasmart.ai;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Chi phí AI toàn hệ thống theo ngày UTC (không có dữ liệu người dùng nên không dùng {@code UserOwnedRepository}). */
public interface AiCostDailyRepository extends Repository<AiCostDaily, AiCostDaily.Key> {

	List<AiCostDaily> findByDayOrderByProviderAscModelAsc(LocalDate day);

	/** Tổng chi phí ước tính của mọi nhà cung cấp trong ngày, để so với trần (kiến trúc mục 8.3). */
	@Query("select coalesce(sum(c.estimatedCostUsd), 0) from AiCostDaily c where c.day = :day")
	BigDecimal sumEstimatedCostUsd(@Param("day") LocalDate day);

}
