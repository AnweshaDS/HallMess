package com.hallmess.report.dto;

import java.util.List;

public record WasteReportResponse(
        String month,
        List<WasteReportRow> rows,
        long totalOptedIn,
        long totalScanned,
        long totalWasted
) {
}
