package com.example.cdcsample.dto;

/** Lỗi của một dòng trong file Excel (số dòng tính từ 1, tính cả header). */
public record RowError(int row, String reason) {
}
