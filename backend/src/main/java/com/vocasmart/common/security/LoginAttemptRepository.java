package com.vocasmart.common.security;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Bảng {@code login_attempt} không chứa dữ liệu của người dùng đã đăng nhập (khóa theo tên, không theo
 * {@code userId}), nên không dùng {@code UserOwnedRepository}.
 */
interface LoginAttemptRepository extends JpaRepository<LoginAttempt, UUID> {

	/**
	 * Thời điểm các lần sai trong cửa sổ, chỉ tính sau lần đăng nhập đúng gần nhất, mới nhất trước.
	 */
	@Query("""
			select a.attemptedAt from LoginAttempt a
			where a.usernameKey = :key and a.success = false and a.attemptedAt > :since
			  and a.attemptedAt > coalesce((select max(s.attemptedAt) from LoginAttempt s
			                                where s.usernameKey = :key and s.success = true), :since)
			order by a.attemptedAt desc
			""")
	List<Instant> recentFailures(@Param("key") String key, @Param("since") Instant since);

	@Modifying
	@Query("delete from LoginAttempt a where a.attemptedAt < :before")
	int deleteOlderThan(@Param("before") Instant before);

	@Modifying
	@Query("delete from LoginAttempt a where a.usernameKey = :key")
	int deleteByKey(@Param("key") String key);

}
