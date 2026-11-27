package com.hallmess.report.export;

import java.util.List;

/** Implementor side of the Bridge: knows how to write tabular data in one file format. */
public interface Exporter {

    /** Short format name used in the API and as the file extension, for example "csv". */
    String format();

    String contentType();

    byte[] export(String title, List<String> headers, List<List<String>> rows);
}
