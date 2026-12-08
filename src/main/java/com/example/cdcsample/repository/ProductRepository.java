package com.example.cdcsample.repository;

import com.example.cdcsample.domain.ProductEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<ProductEntity, Long> {

	List<ProductEntity> findByDeletedFalse();

	/** Chặn mọi luồng ghi khác tới khi transaction hiện tại kết thúc; đọc vẫn chạy bình thường. */
	@Modifying
	@Query(value = "LOCK TABLE products IN EXCLUSIVE MODE", nativeQuery = true)
	void lockForWrite();
}
