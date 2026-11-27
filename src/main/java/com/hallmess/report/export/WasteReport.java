package com.hallmess.report.export;

import com.hallmess.report.dto.WasteReportResponse;
import com.hallmess.report.dto.WasteReportRow;

import java.util.ArrayList;
import java.util.List;

/** Refined abstraction: the monthly food-waste report. */
public class WasteReport extends Report {

    private final WasteReportResponse data;

    public WasteReport(WasteReportResponse data, Exporter exporter) {
        super(exporter);
        this.data = data;
    }

    @Override
    protected String title() {
        return "Food waste report " + data.month();
    }

    @Override
    protected List<String> headers() {
        return List.of("Date", "Meal", "Opted in", "Scanned", "Wasted");
    }

    @Override
    protected List<List<String>> rows() {
        List<List<String>> rows = new ArrayList<>();
        for (WasteReportRow row : data.rows()) {
            rows.add(List.of(row.mealDate().toString(), row.type().name(),
                    String.valueOf(row.optedIn()), String.valueOf(row.scanned()), String.valueOf(row.wasted())));
        }
        rows.add(List.of("Total", "", String.valueOf(data.totalOptedIn()),
                String.valueOf(data.totalScanned()), String.valueOf(data.totalWasted())));
        return rows;
    }

    @Override
    protected String baseFileName() {
        return "waste-report-" + data.month();
    }
}
