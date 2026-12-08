package com.example.cdcsample.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.cdcsample.importer.ExcelProductParser.ParseResult;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ExcelProductParserTest {

	@Test
	void parsesValidRowsAndReportsBadRows() throws IOException {
		byte[] file = workbook(
				new String[] {"productId", "productName", "units", "categories", "isActive"},
				new String[] {"123", "Kẽm", "box;piece", "CAT-1|Điện tử;CAT-2|Gia dụng", "true"},
				new String[] {"abc", "Lỗi id", "", "", "false"},
				new String[] {"124", "", "", "", "false"},
				new String[] {"125", "Sai cat", "", "CAT-1-thiếu-pipe", "true"});

		ParseResult result = ExcelProductParser.parse(new ByteArrayInputStream(file));

		assertThat(result.rows()).hasSize(1);
		assertThat(result.rows().get(0).row()).isEqualTo(2);
		assertThat(result.rows().get(0).snapshot().units()).containsExactly("box", "piece");
		assertThat(result.rows().get(0).snapshot().categories()).hasSize(2);
		assertThat(result.rows().get(0).snapshot().active()).isTrue();
		assertThat(result.errors()).hasSize(3);
	}

	@Test
	void rejectsFileWithoutRequiredHeader() throws IOException {
		byte[] file = workbook(new String[] {"sku", "color"}, new String[] {"x", "y"});

		assertThatThrownBy(() -> ExcelProductParser.parse(new ByteArrayInputStream(file)))
				.isInstanceOf(InvalidImportException.class)
				.hasMessageContaining("productId");
	}

	@Test
	void rejectsNonExcelContent() {
		byte[] garbage = "không phải excel".getBytes();

		assertThatThrownBy(() -> ExcelProductParser.parse(new ByteArrayInputStream(garbage)))
				.isInstanceOf(InvalidImportException.class);
	}

	private static byte[] workbook(String[]... lines) throws IOException {
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Sheet sheet = wb.createSheet("products");
			for (int i = 0; i < lines.length; i++) {
				Row row = sheet.createRow(i);
				for (int j = 0; j < lines[i].length; j++) {
					row.createCell(j).setCellValue(lines[i][j]);
				}
			}
			wb.write(out);
			return out.toByteArray();
		}
	}
}
