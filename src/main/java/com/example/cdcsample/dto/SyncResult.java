package com.example.cdcsample.dto;

/** Kết quả một lần đồng bộ toàn bộ (cơ chế cron). */
public record SyncResult(int inserted, int updated, int unchanged, int deleted) {
}
