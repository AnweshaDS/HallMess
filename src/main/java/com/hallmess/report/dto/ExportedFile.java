package com.hallmess.report.dto;

public record ExportedFile(byte[] content, String contentType, String fileName) {
}