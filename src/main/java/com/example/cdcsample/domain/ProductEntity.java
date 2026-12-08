package com.example.cdcsample.domain;

import com.example.cdcsample.dto.CategoryValue;
import com.example.cdcsample.dto.ProductSnapshot;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "products")
public class ProductEntity {

	@Id
	@Column(name = "product_id")
	private Long productId;

	private String sku;

	@Column(name = "partner_sku")
	private String partnerSku;

	@Column(name = "product_name")
	private String productName;

	@Column(name = "asset_type")
	private String assetType;

	@Column(name = "has_serial")
	private boolean hasSerial;

	@Column(name = "has_expiration")
	private boolean hasExpiration;

	private String color;

	private String size;

	@Column(length = 4000)
	private String description;

	@Column(name = "is_active")
	private boolean active;

	@JdbcTypeCode(SqlTypes.JSON)
	private List<String> units;

	@JdbcTypeCode(SqlTypes.JSON)
	private List<CategoryValue> categories;

	private boolean deleted;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	@CreationTimestamp
	@Column(name = "created_at", updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at")
	private Instant updatedAt;

	protected ProductEntity() {
	}

	public static ProductEntity from(ProductSnapshot snapshot) {
		ProductEntity entity = new ProductEntity();
		entity.productId = snapshot.productId();
		entity.applySnapshot(snapshot);
		return entity;
	}

	/** Ghi đè toàn bộ nội dung nghiệp vụ từ snapshot (không đụng tới trạng thái xoá và timestamp). */
	public void applySnapshot(ProductSnapshot s) {
		this.sku = s.sku();
		this.partnerSku = s.partnerSku();
		this.productName = s.productName();
		this.assetType = s.assetType();
		this.hasSerial = s.hasSerial();
		this.hasExpiration = s.hasExpiration();
		this.color = s.color();
		this.size = s.size();
		this.description = s.description();
		this.active = s.active();
		this.units = s.units();
		this.categories = s.categories();
	}

	public ProductSnapshot toSnapshot() {
		return new ProductSnapshot(productId, sku, partnerSku, productName, assetType, hasSerial,
				hasExpiration, color, size, description, active, units, categories);
	}

	public void markDeleted(Instant now) {
		this.deleted = true;
		this.deletedAt = now;
	}

	public void restore() {
		this.deleted = false;
		this.deletedAt = null;
	}

	public Long getProductId() {
		return productId;
	}

	public boolean isDeleted() {
		return deleted;
	}

	public Instant getDeletedAt() {
		return deletedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
