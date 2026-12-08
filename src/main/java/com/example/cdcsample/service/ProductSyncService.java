package com.example.cdcsample.service;

import com.example.cdcsample.domain.ProductEntity;
import com.example.cdcsample.dto.ProductSnapshot;
import com.example.cdcsample.dto.SyncOutcome;
import com.example.cdcsample.dto.SyncResult;
import com.example.cdcsample.repository.ProductRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lõi đồng bộ dùng chung cho cả 3 cơ chế: so sánh với DB rồi mới ghi. */
@Service
public class ProductSyncService {

	private final ProductRepository repository;

	public ProductSyncService(ProductRepository repository) {
		this.repository = repository;
	}

	/** Lock trước rồi mới lấy dữ liệu nguồn, để không luồng nào ghi chen giữa lúc lấy và lúc ghi. */
	@Transactional
	public SyncResult lockAndSyncFull(Supplier<List<ProductSnapshot>> source) {
		repository.lockForWrite();
		return syncFull(source.get());
	}

	/** Như trên cho một product; nguồn trả về empty nghĩa là product đã bị xoá. */
	@Transactional
	public SyncOutcome lockAndSync(long productId, Supplier<Optional<ProductSnapshot>> source) {
		repository.lockForWrite();
		return source.get()
				.map(this::upsert)
				.orElseGet(() -> softDelete(productId));
	}

	/** Upsert một dòng import: cột không có trong file thì giữ giá trị đang lưu. */
	@Transactional
	public SyncOutcome lockAndImport(ProductSnapshot incoming, Set<String> columns) {
		repository.lockForWrite();
		return upsert(repository.findById(incoming.productId())
				.map(existing -> incoming.keepMissing(existing.toSnapshot(), columns))
				.orElse(incoming));
	}

	/** INSERT nếu chưa có, khôi phục nếu đã soft-delete, UPDATE nếu khác nội dung, còn lại UNCHANGED. */
	@Transactional
	public SyncOutcome upsert(ProductSnapshot incoming) {
		Optional<ProductEntity> found = repository.findById(incoming.productId());
		if (found.isEmpty()) {
			repository.save(ProductEntity.from(incoming));
			return SyncOutcome.INSERTED;
		}
		ProductEntity existing = found.get();
		if (existing.isDeleted()) {
			existing.applySnapshot(incoming);
			existing.restore();
			return SyncOutcome.UPDATED;
		}
		if (existing.toSnapshot().equals(incoming)) {
			return SyncOutcome.UNCHANGED;
		}
		existing.applySnapshot(incoming);
		return SyncOutcome.UPDATED;
	}

	/** Soft delete. Không xoá cứng bản ghi nào. */
	@Transactional
	public SyncOutcome softDelete(long productId) {
		return repository.findById(productId)
				.map(entity -> {
					if (entity.isDeleted()) {
						return SyncOutcome.UNCHANGED;
					}
					entity.markDeleted(Instant.now());
					return SyncOutcome.DELETED;
				})
				.orElse(SyncOutcome.IGNORED);
	}

	/** Đồng bộ toàn bộ: upsert mọi product từ nguồn, soft-delete product đang active mà nguồn không còn. */
	@Transactional
	public SyncResult syncFull(List<ProductSnapshot> sourceProducts) {
		int inserted = 0;
		int updated = 0;
		int unchanged = 0;
		int deleted = 0;

		Set<Long> seen = new HashSet<>();
		for (ProductSnapshot snapshot : sourceProducts) {
			seen.add(snapshot.productId());
			switch (upsert(snapshot)) {
				case INSERTED -> inserted++;
				case UPDATED -> updated++;
				default -> unchanged++;
			}
		}

		Instant now = Instant.now();
		for (ProductEntity entity : repository.findByDeletedFalse()) {
			if (!seen.contains(entity.getProductId())) {
				entity.markDeleted(now);
				deleted++;
			}
		}
		return new SyncResult(inserted, updated, unchanged, deleted);
	}
}
