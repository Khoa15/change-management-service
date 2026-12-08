package com.example.cdcsample.importer;

/** File import sai cấu trúc (không phải xlsx, thiếu header bắt buộc...). */
public class InvalidImportException extends RuntimeException {

	public InvalidImportException(String message) {
		super(message);
	}
}
