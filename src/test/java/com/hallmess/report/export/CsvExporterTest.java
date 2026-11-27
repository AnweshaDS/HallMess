package com.hallmess.report.export;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvExporterTest {

    private final CsvExporter exporter = new CsvExporter();

    @Test
    void export_writesHeaderThenRows() {
        byte[] bytes = exporter.export("Title", List.of("Date", "Meal"),
                List.of(List.of("2026-12-05", "LUNCH")));

        assertEquals("Date,Meal\r\n2026-12-05,LUNCH\r\n", new String(bytes, StandardCharsets.UTF_8));
    }

    @Test
    void export_quotesFieldsWithCommasAndQuotes() {
        byte[] bytes = exporter.export("Title", List.of("A", "B"),
                List.of(List.of("a,b", "say \"hi\"")));

        assertEquals("A,B\r\n\"a,b\",\"say \"\"hi\"\"\"\r\n", new String(bytes, StandardCharsets.UTF_8));
    }

    @Test
    void metadata_isCsv() {
        assertEquals("csv", exporter.format());
        assertEquals("text/csv", exporter.contentType());
    }
}
