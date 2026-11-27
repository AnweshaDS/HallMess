package com.hallmess.report.export;

import com.hallmess.report.dto.ExportedFile;

import java.util.List;

/**
 * Abstraction side of the Bridge. A report decides WHAT is written (title, columns, rows);
 * the Exporter it holds decides HOW (CSV, PDF, ...). The two vary independently.
 */
public abstract class Report {

    private final Exporter exporter;

    protected Report(Exporter exporter) {
        this.exporter = exporter;
    }

    protected abstract String title();

    protected abstract List<String> headers();

    protected abstract List<List<String>> rows();

    protected abstract String baseFileName();

    public final ExportedFile export() {
        byte[] content = exporter.export(title(), headers(), rows());
        return new ExportedFile(content, exporter.contentType(), baseFileName() + "." + exporter.format());
    }
}
