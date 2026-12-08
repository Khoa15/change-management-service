package com.example.cdcsample.service;

import com.example.cdcsample.dto.ImportReport;
import com.example.cdcsample.dto.RowError;
import com.example.cdcsample.dto.SyncOutcome;
import com.example.cdcsample.importer.ExcelProductParser;
import com.example.cdcsample.importer.ExcelProductParser.ParseResult;
import com.example.cdcsample.importer.ExcelProductParser.ParsedRow;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** Cơ chế file import: parse Excel, upsert từng dòng, không xoá. */
@Service
public class ProductImportService {

	private final ProductSyncService syncService;

	public ProductImportService(ProductSyncService syncService) {
		this.syncService = syncService;
	}

	public ImportReport importExcel(InputStream in) throws IOException {
		ParseResult parsed = ExcelProductParser.parse(in);
		List<RowError> failed = new ArrayList<>(parsed.errors());
		int inserted = 0;
		int updated = 0;
		int unchanged = 0;

		for (ParsedRow row : parsed.rows()) {
			try {
				SyncOutcome outcome = syncService.lockAndImport(row.snapshot(), parsed.columns());
				switch (outcome) {
					case INSERTED -> inserted++;
					case UPDATED -> updated++;
					default -> unchanged++;
				}
			} catch (RuntimeException ex) {
				failed.add(new RowError(row.row(), ex.getMessage()));
			}
		}
		return new ImportReport(inserted, updated, unchanged, failed);
	}
}
