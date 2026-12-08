package com.example.cdcsample.dto;

import java.util.List;

/** Báo cáo kết quả upload Excel (cơ chế file import). */
public record ImportReport(int inserted, int updated, int unchanged, List<RowError> failed) {
}
