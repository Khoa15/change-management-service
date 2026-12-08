package com.example.cdcsample.importer;

import com.example.cdcsample.dto.CategoryValue;
import com.example.cdcsample.dto.ProductSnapshot;
import com.example.cdcsample.dto.RowError;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Định dạng file: sheet đầu tiên, dòng 1 là header (tên cột trùng tên field JSON),
 * mỗi dòng là một product. units: "a;b". categories: "code|name;code|name".
 */
public final class ExcelProductParser {

	private static final List<String> REQUIRED_HEADERS = List.of("productId", "productName");

	public record ParsedRow(int row, ProductSnapshot snapshot) {
	}

	public record ParseResult(Set<String> columns, List<ParsedRow> rows, List<RowError> errors) {
	}

	private ExcelProductParser() {
	}

	public static ParseResult parse(InputStream in) throws IOException {
		Workbook workbook;
		try {
			workbook = new XSSFWorkbook(in);
		} catch (RuntimeException ex) {
			throw new InvalidImportException("File không phải .xlsx hợp lệ");
		}

		try (workbook) {
			Sheet sheet = workbook.getSheetAt(0);
			DataFormatter fmt = new DataFormatter();

			Row header = sheet.getRow(sheet.getFirstRowNum());
			if (header == null) {
				throw new InvalidImportException("File không có dòng header");
			}
			Map<String, Integer> cols = new HashMap<>();
			for (Cell cell : header) {
				cols.put(fmt.formatCellValue(cell).trim(), cell.getColumnIndex());
			}
			for (String required : REQUIRED_HEADERS) {
				if (!cols.containsKey(required)) {
					throw new InvalidImportException("Thiếu cột bắt buộc: " + required);
				}
			}

			List<ParsedRow> rows = new ArrayList<>();
			List<RowError> errors = new ArrayList<>();
			for (int i = sheet.getFirstRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
				Row row = sheet.getRow(i);
				if (row == null) {
					continue;
				}
				int excelRow = i + 1;
				try {
					rows.add(new ParsedRow(excelRow, toSnapshot(row, cols, fmt)));
				} catch (IllegalArgumentException ex) {
					errors.add(new RowError(excelRow, ex.getMessage()));
				}
			}
			return new ParseResult(Set.copyOf(cols.keySet()), rows, errors);
		}
	}

	private static ProductSnapshot toSnapshot(Row row, Map<String, Integer> cols, DataFormatter fmt) {
		String idText = text(row, cols, fmt, "productId");
		long productId;
		try {
			productId = Long.parseLong(idText);
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException("productId không hợp lệ: '" + idText + "'");
		}
		String productName = text(row, cols, fmt, "productName");
		if (productName.isBlank()) {
			throw new IllegalArgumentException("productName trống");
		}
		return new ProductSnapshot(
				productId,
				text(row, cols, fmt, "sku"),
				text(row, cols, fmt, "partnerSKU"),
				productName,
				text(row, cols, fmt, "assetType"),
				bool(row, cols, fmt, "hasSerial"),
				bool(row, cols, fmt, "hasExpiration"),
				text(row, cols, fmt, "color"),
				text(row, cols, fmt, "size"),
				text(row, cols, fmt, "description"),
				bool(row, cols, fmt, "isActive"),
				splitUnits(text(row, cols, fmt, "units")),
				parseCategories(text(row, cols, fmt, "categories")));
	}

	private static String text(Row row, Map<String, Integer> cols, DataFormatter fmt, String column) {
		Integer index = cols.get(column);
		if (index == null) {
			return "";
		}
		Cell cell = row.getCell(index);
		return cell == null ? "" : fmt.formatCellValue(cell).trim();
	}

	private static boolean bool(Row row, Map<String, Integer> cols, DataFormatter fmt, String column) {
		String value = text(row, cols, fmt, column);
		return value.equalsIgnoreCase("true") || value.equals("1");
	}

	private static List<String> splitUnits(String text) {
		List<String> units = new ArrayList<>();
		for (String part : text.split(";")) {
			if (!part.isBlank()) {
				units.add(part.trim());
			}
		}
		return units;
	}

	private static List<CategoryValue> parseCategories(String text) {
		List<CategoryValue> categories = new ArrayList<>();
		for (String entry : text.split(";")) {
			if (entry.isBlank()) {
				continue;
			}
			String[] parts = entry.split("\\|", -1);
			if (parts.length != 2) {
				throw new IllegalArgumentException("categories sai định dạng (cần code|name): '" + entry + "'");
			}
			categories.add(new CategoryValue(parts[0].trim(), parts[1].trim()));
		}
		return categories;
	}
}
