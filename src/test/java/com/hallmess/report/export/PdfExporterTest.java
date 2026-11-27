package com.hallmess.report.export;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfExporterTest {

    private final PdfExporter exporter = new PdfExporter();

    @Test
    void export_producesAPdfDocument() {
        byte[] pdf = exporter.export("Food waste report 2026-12", List.of("Date", "Meal", "Wasted"),
                List.of(List.of("2026-12-05", "LUNCH", "5"), List.of("Total", "", "5")));

        assertTrue(pdf.length > 0);
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
    }

    @Test
    void export_withNoRows_stillProducesAPdfDocument() {
        byte[] pdf = exporter.export("Empty", List.of("Date", "Meal"), List.of());

        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        assertEquals("application/pdf", exporter.contentType());
    }
}
