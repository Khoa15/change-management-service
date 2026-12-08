package com.example.cdcsample.scheduler;

import com.example.cdcsample.client.EmulatorClient;
import com.example.cdcsample.dto.SyncResult;
import com.example.cdcsample.service.ProductSyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.scheduling.annotation.Scheduled;

/** Cơ chế cron: định kỳ query toàn bộ product từ emulator rồi đồng bộ. */
@Component
@ConditionalOnProperty(prefix = "cdc.sync.cron", name = "enabled", havingValue = "true")
public class EmulatorSyncJob {

	private static final Logger log = LoggerFactory.getLogger(EmulatorSyncJob.class);

	private final EmulatorClient emulatorClient;
	private final ProductSyncService syncService;

	public EmulatorSyncJob(EmulatorClient emulatorClient, ProductSyncService syncService) {
		this.emulatorClient = emulatorClient;
		this.syncService = syncService;
	}

	@Scheduled(cron = "${cdc.sync.cron.expression}")
	public void run() {
		try {
			SyncResult result = syncService.lockAndSyncFull(emulatorClient::listProducts);
			log.info("cron sync: fetched={} inserted={} updated={} unchanged={} deleted={}",
					result.inserted() + result.updated() + result.unchanged(), result.inserted(), result.updated(), result.unchanged(), result.deleted());
		} catch (RestClientException ex) {
			log.warn("cron sync bỏ qua vì emulator lỗi: {}", ex.getMessage());
		}
	}
}
