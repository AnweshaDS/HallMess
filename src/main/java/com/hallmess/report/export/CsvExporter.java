package com.hallmess.report.export;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class CsvExporter implements Exporter {

    private static final String LINE_END = "\r\n";

    @Override
    public String format() {
        return "csv";
    }

    @Override
    public String contentType() {
        return "text/csv";
    }

    /** CSV is plain data, so the title is not written. */
    @Override
    public byte[] export(String title, List<String> headers, List<List<String>> rows) {
        StringBuilder csv = new StringBuilder();
        csv.append(line(headers));
        rows.forEach(row -> csv.append(line(row)));
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String line(List<String> fields) {
        return fields.stream().map(CsvExporter::escape).collect(Collectors.joining(",")) + LINE_END;
    }

    private static String escape(String value) {
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        return needsQuotes ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }
}
