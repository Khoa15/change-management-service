package com.example.cdcsample.service;

import com.example.cdcsample.dto.ProductSnapshot;
import com.example.cdcsample.repository.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductQueryService {

	private final ProductRepository repository;

	public ProductQueryService(ProductRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public List<ProductSnapshot> listActive() {
		return repository.findByDeletedFalse().stream()
				.map(entity -> entity.toSnapshot())
				.toList();
	}

	@Transactional(readOnly = true)
	public Optional<ProductSnapshot> findActive(long productId) {
		return repository.findById(productId)
				.filter(entity -> !entity.isDeleted())
				.map(entity -> entity.toSnapshot());
	}
}
