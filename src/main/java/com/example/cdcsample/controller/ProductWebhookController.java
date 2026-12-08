package com.example.cdcsample.controller;

import com.example.cdcsample.dto.ProductChangeEvent;
import com.example.cdcsample.dto.SyncOutcome;
import com.example.cdcsample.service.ProductWebhookService;
import jakarta.validation.Valid;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cơ chế webhook: nhận callback từ emulator. */
@RestController
@RequestMapping("/api/callbacks")
@ConditionalOnProperty(prefix = "cdc.sync.webhook", name = "enabled", havingValue = "true")
public class ProductWebhookController {

	private static final Logger log = LoggerFactory.getLogger(ProductWebhookController.class);

	private final ProductWebhookService webhookService;

	public ProductWebhookController(ProductWebhookService webhookService) {
		this.webhookService = webhookService;
	}

	@PostMapping("/product-changes")
	public Map<String, String> receive(@Valid @RequestBody ProductChangeEvent event) {
		SyncOutcome outcome = webhookService.handle(event);
		log.info("webhook eventId={} eventType={} productId={} -> {}",
				event.eventId(), event.eventType(), event.productId(), outcome);
		return Map.of("eventId", event.eventId(), "action", outcome.name());
	}
}
