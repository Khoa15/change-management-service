package com.example.cdcsample.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Set;

/** Trạng thái một Product ở dạng trung gian, dùng chung cho cả 3 cơ chế nạp dữ liệu. */
public record ProductSnapshot(
		long productId,
		String sku,
		@JsonProperty("partnerSKU") String partnerSku,
		String productName,
		String assetType,
		boolean hasSerial,
		boolean hasExpiration,
		String color,
		String size,
		String description,
		@JsonProperty("isActive") boolean active,
		List<String> units,
		List<CategoryValue> categories) {

	public ProductSnapshot {
		units = units == null ? List.of() : List.copyOf(units);
		categories = categories == null ? List.of() : List.copyOf(categories);
	}

	/** Lấy giá trị từ {@code old} cho những field mà {@code columns} (tên field JSON) không có. */
	public ProductSnapshot keepMissing(ProductSnapshot old, Set<String> columns) {
		return new ProductSnapshot(
				productId,
				columns.contains("sku") ? sku : old.sku,
				columns.contains("partnerSKU") ? partnerSku : old.partnerSku,
				columns.contains("productName") ? productName : old.productName,
				columns.contains("assetType") ? assetType : old.assetType,
				columns.contains("hasSerial") ? hasSerial : old.hasSerial,
				columns.contains("hasExpiration") ? hasExpiration : old.hasExpiration,
				columns.contains("color") ? color : old.color,
				columns.contains("size") ? size : old.size,
				columns.contains("description") ? description : old.description,
				columns.contains("isActive") ? active : old.active,
				columns.contains("units") ? units : old.units,
				columns.contains("categories") ? categories : old.categories);
	}
}
