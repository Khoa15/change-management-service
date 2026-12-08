package com.example.cdcsample.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import com.example.cdcsample.client.EmulatorClient;
import com.example.cdcsample.dto.CategoryValue;
import com.example.cdcsample.dto.EventType;
import com.example.cdcsample.dto.ProductChangeEvent;
import com.example.cdcsample.dto.ProductSnapshot;
import com.example.cdcsample.repository.ProductRepository;
import com.example.cdcsample.scheduler.EmulatorSyncJob;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Cần PostgreSQL thật vì LOCK TABLE không chạy trên H2. Test XOÁ SẠCH bảng products của DB được trỏ tới:
 * <pre>
 * docker run --rm -d --name cdc-test-pg -p 55432:5432 -e POSTGRES_PASSWORD=cdc -e POSTGRES_USER=cdc -e POSTGRES_DB=cdc postgres:16
 * CDC_TEST_PG_URL=jdbc:postgresql://localhost:55432/cdc ./gradlew test
 * </pre>
 */
@EnabledIfEnvironmentVariable(named = "CDC_TEST_PG_URL", matches = ".+")
@SpringBootTest(properties = {
		"spring.datasource.url=${CDC_TEST_PG_URL}",
		"cdc.sync.cron.expression=-"
})
class PostgresSyncTest {

	@Autowired
	private ProductRepository repository;

	@Autowired
	private ProductSyncService syncService;

	@Autowired
	private ProductWebhookService webhookService;

	@Autowired
	private ProductImportService importService;

	@Autowired
	private EmulatorSyncJob syncJob;

	@MockitoBean
	private EmulatorClient emulatorClient;

	@BeforeEach
	void clean() {
		repository.deleteAll();
	}

	@Test
	void webhookDuringCronFetchIsNotOverwrittenByStaleList() throws Exception {
		syncService.upsert(snapshot(1, "Ghế"));
		when(emulatorClient.getProduct(anyLong())).thenAnswer(call -> {
			long id = call.getArgument(0);
			return Optional.of(snapshot(id, id == 1 ? "Ghế xoay" : "Tủ"));
		});
		CompletableFuture<Void> webhooks = new CompletableFuture<>();
		when(emulatorClient.listProducts()).thenAnswer(call -> {
			new Thread(() -> {
				try {
					webhookService.handle(event(1));
					webhookService.handle(event(2));
					webhooks.complete(null);
				} catch (RuntimeException ex) {
					webhooks.completeExceptionally(ex);
				}
			}).start();
			try {
				webhooks.get(1, TimeUnit.SECONDS);
			} catch (TimeoutException expectedWhenLocked) {
				// webhook đang chờ lock
			}
			return List.of(snapshot(1, "Ghế"));
		});

		syncJob.run();
		webhooks.get(10, TimeUnit.SECONDS);

		assertThat(repository.findById(1L).orElseThrow().toSnapshot().productName()).isEqualTo("Ghế xoay");
		assertThat(repository.findById(2L).orElseThrow().isDeleted()).isFalse();
	}

	@Test
	void importKeepsValuesOfColumnsNotInFile() throws IOException {
		syncService.upsert(snapshot(9001, "Bàn gỗ"));

		importService.importExcel(xlsx(new String[] {"productId", "productName"},
				new String[] {"9001", "Bàn gỗ sồi"}));

		assertThat(repository.findById(9001L).orElseThrow().toSnapshot()).isEqualTo(snapshot(9001, "Bàn gỗ sồi"));
	}

	@Test
	void importClearsValueWhenColumnPresentButCellEmpty() throws IOException {
		syncService.upsert(snapshot(9001, "Bàn gỗ"));

		importService.importExcel(xlsx(new String[] {"productId", "productName", "color"},
				new String[] {"9001", "Bàn gỗ", ""}));

		ProductSnapshot saved = repository.findById(9001L).orElseThrow().toSnapshot();
		assertThat(saved.color()).isEmpty();
		assertThat(saved.size()).isEqualTo("XXL");
	}

	private static ProductChangeEvent event(long id) {
		return new ProductChangeEvent("e" + id, EventType.UPDATED, id, Instant.now());
	}

	private static ProductSnapshot snapshot(long id, String name) {
		return new ProductSnapshot(id, "SKU", "PSKU", name, "Single", true, true, "Red", "XXL", "Mô tả", true,
				List.of("box"), List.of(new CategoryValue("CAT-1", "Điện tử")));
	}

	private static ByteArrayInputStream xlsx(String[]... lines) throws IOException {
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			var sheet = wb.createSheet();
			for (int i = 0; i < lines.length; i++) {
				var row = sheet.createRow(i);
				for (int j = 0; j < lines[i].length; j++) {
					row.createCell(j).setCellValue(lines[i][j]);
				}
			}
			wb.write(out);
			return new ByteArrayInputStream(out.toByteArray());
		}
	}
}
