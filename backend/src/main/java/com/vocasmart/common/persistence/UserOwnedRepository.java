package com.vocasmart.common.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

/**
 * Gốc của mọi repository dữ liệu người dùng (kiến trúc mục 6.3). Không kế thừa {@code JpaRepository} nên không có
 * {@code findById(id)}, {@code findAll()}: mọi method tự khai báo phải có {@code userId}, quên lọc thì không có method
 * để gọi. Entity phải có thuộc tính {@code userId}.
 */
@NoRepositoryBean
public interface UserOwnedRepository<T, ID> extends Repository<T, ID> {

	Optional<T> findByIdAndUserId(ID id, UUID userId);

	T saveAndFlush(T entity);

	void delete(T entity);

}
