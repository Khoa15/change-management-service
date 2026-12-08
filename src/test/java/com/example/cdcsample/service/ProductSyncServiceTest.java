package com.example.cdcsample.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.cdcsample.dto.CategoryValue;
import com.example.cdcsample.dto.ProductSnapshot;
import com.example.cdcsample.dto.SyncOutcome;
import com.example.cdcsample.dto.SyncResult;
import com.example.cdcsample.repository.ProductRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:synctest;DB_CLOSE_DELAY=-1",
		"cdc.sync.cron.enabled=false",
		"cdc.sync.webhook.enabled=false",
		"cdc.import.enabled=false"
})
class ProductSyncServiceTest {

	@Autowired
	private ProductSyncService syncService;

	@Autowired
	private ProductRepository repository;

	@BeforeEach
	void clean() {
		repository.deleteAll();
	}

	@Test
	void upsertInsertsThenDetectsUnchangedAndUpdated() {
		ProductSnapshot p = snapshot(1L, "Kẽm");
		assertThat(syncService.upsert(p)).isEqualTo(SyncOutcome.INSERTED);
		assertThat(syncService.upsert(p)).isEqualTo(SyncOutcome.UNCHANGED);

		ProductSnapshot changed = snapshot(1L, "Kẽm mới");
		assertThat(syncService.upsert(changed)).isEqualTo(SyncOutcome.UPDATED);
		assertThat(repository.findById(1L).orElseThrow().toSnapshot()).isEqualTo(changed);
	}

	@Test
	void softDeleteKeepsRowAndRestoreOnReappear() {
		syncService.upsert(snapshot(2L, "Thiếc"));

		assertThat(syncService.softDelete(2L)).isEqualTo(SyncOutcome.DELETED);
		assertThat(repository.findById(2L).orElseThrow().isDeleted()).isTrue();
		assertThat(repository.findByDeletedFalse()).isEmpty();
		assertThat(syncService.softDelete(2L)).isEqualTo(SyncOutcome.UNCHANGED);

		assertThat(syncService.upsert(snapshot(2L, "Thiếc"))).isEqualTo(SyncOutcome.UPDATED);
		assertThat(repository.findById(2L).orElseThrow().isDeleted()).isFalse();
	}

	@Test
	void softDeleteUnknownIdIsIgnored() {
		assertThat(syncService.softDelete(999L)).isEqualTo(SyncOutcome.IGNORED);
	}

	@Test
	void syncFullInsertsUpdatesAndSoftDeletesMissing() {
		syncService.upsert(snapshot(10L, "A"));
		syncService.upsert(snapshot(11L, "B"));
		syncService.upsert(snapshot(12L, "C"));

		SyncResult result = syncService.syncFull(List.of(
				snapshot(10L, "A"),
				snapshot(11L, "B đổi tên"),
				snapshot(13L, "D")));

		assertThat(result).isEqualTo(new SyncResult(1, 1, 1, 1));
		assertThat(repository.findById(12L).orElseThrow().isDeleted()).isTrue();
		assertThat(repository.findById(13L).orElseThrow().isDeleted()).isFalse();
	}

	private static ProductSnapshot snapshot(long id, String name) {
		return new ProductSnapshot(id, "SKU-" + id, "PSKU-" + id, name, "Single",
				true, true, "Red", "XXL", "Mô tả", true,
				List.of("box", "piece"),
				List.of(new CategoryValue("CAT-1", "Điện tử")));
	}
}
