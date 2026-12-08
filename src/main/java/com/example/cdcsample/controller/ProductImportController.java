package com.example.cdcsample.controller;

import com.example.cdcsample.dto.ImportReport;
import com.example.cdcsample.importer.InvalidImportException;
import com.example.cdcsample.service.ProductImportService;
import java.io.IOException;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Cơ chế file import: client upload file .xlsx. */
@RestController
@RequestMapping("/api/imports")
@ConditionalOnProperty(prefix = "cdc.import", name = "enabled", havingValue = "true")
public class ProductImportController {

	private final ProductImportService importService;

	public ProductImportController(ProductImportService importService) {
		this.importService = importService;
	}

	@PostMapping(value = "/products", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ImportReport upload(@RequestParam("file") MultipartFile file) throws IOException {
		if (file.isEmpty()) {
			throw new InvalidImportException("File rỗng");
		}
		return importService.importExcel(file.getInputStream());
	}

	@ExceptionHandler(InvalidImportException.class)
	public ResponseEntity<Map<String, String>> invalid(InvalidImportException ex) {
		return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
	}
}
