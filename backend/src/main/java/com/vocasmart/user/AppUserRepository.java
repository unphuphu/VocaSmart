package com.vocasmart.user;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Bảng tài khoản. Tên đăng nhập luôn lưu dạng chữ thường nên tìm theo giá trị đã chuẩn hóa.
 */
public interface AppUserRepository extends Repository<AppUser, UUID> {

	Optional<AppUser> findById(UUID id);

	/**
	 * {@code SELECT ... FOR UPDATE} dòng tài khoản: tuần tự hóa các thao tác kiểm tra giới hạn số lượng rồi
	 * {@code INSERT} của cùng một người (kiến trúc mục 6.3). Gọi trong transaction.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from AppUser u where u.id = :id")
	Optional<AppUser> lockById(@Param("id") UUID id);

	Optional<AppUser> findByUsername(String username);

	boolean existsByUsername(String username);

	AppUser saveAndFlush(AppUser user);

	/**
	 * Xóa tài khoản. Mọi bảng dữ liệu người dùng có khóa ngoại {@code ON DELETE CASCADE} tới {@code app_user} nên
	 * PostgreSQL xóa theo (kiến trúc mục 4.1).
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from AppUser u where u.id = :id")
	int deleteAccount(@Param("id") UUID id);

}
