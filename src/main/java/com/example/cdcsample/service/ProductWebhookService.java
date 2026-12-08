package com.example.cdcsample.service;

import com.example.cdcsample.client.EmulatorClient;
import com.example.cdcsample.dto.ProductChangeEvent;
import com.example.cdcsample.dto.SyncOutcome;
import org.springframework.stereotype.Service;

/** Cơ chế webhook: callback chỉ báo id, CDC luôn lấy bản mới nhất từ emulator rồi so sánh. */
@Service
public class ProductWebhookService {

	private final EmulatorClient emulatorClient;
	private final ProductSyncService syncService;

	public ProductWebhookService(EmulatorClient emulatorClient, ProductSyncService syncService) {
		this.emulatorClient = emulatorClient;
		this.syncService = syncService;
	}

	public SyncOutcome handle(ProductChangeEvent event) {
		long productId = event.productId();
		return syncService.lockAndSync(productId, () -> emulatorClient.getProduct(productId));
	}
}
