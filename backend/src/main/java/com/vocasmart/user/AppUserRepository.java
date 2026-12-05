package com.vocasmart.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

/**
 * Bảng tài khoản. Tên đăng nhập luôn lưu dạng chữ thường nên tìm theo giá trị đã chuẩn hóa.
 */
public interface AppUserRepository extends Repository<AppUser, UUID> {

	Optional<AppUser> findById(UUID id);

	Optional<AppUser> findByUsername(String username);

	boolean existsByUsername(String username);

	AppUser saveAndFlush(AppUser user);

}
