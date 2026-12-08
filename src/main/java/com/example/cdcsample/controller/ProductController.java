package com.example.cdcsample.controller;

import com.example.cdcsample.dto.ProductSnapshot;
import com.example.cdcsample.service.ProductQueryService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Đọc dữ liệu đã đồng bộ trong PostgreSQL (product chưa bị soft-delete). */
@RestController
@RequestMapping("/api/products")
public class ProductController {

	private final ProductQueryService queryService;

	public ProductController(ProductQueryService queryService) {
		this.queryService = queryService;
	}

	@GetMapping
	public List<ProductSnapshot> list() {
		return queryService.listActive();
	}

	@GetMapping("/{id}")
	public ResponseEntity<ProductSnapshot> get(@PathVariable long id) {
		return queryService.findActive(id)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}
}
