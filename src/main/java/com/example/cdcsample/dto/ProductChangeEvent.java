package com.example.cdcsample.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** Payload callback do Data Emulator bắn sang (cơ chế webhook). */
public record ProductChangeEvent(
		@NotBlank String eventId,
		@NotNull EventType eventType,
		@NotNull Long productId,
		Instant occurredAt) {
}
