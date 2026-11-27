package com.hallmess.report.service;

import com.hallmess.report.dto.ExportedFile;
import com.hallmess.report.export.Exporter;
import com.hallmess.report.export.WasteReport;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReportExportService {

    private final MealReportService reportService;
    private final Map<String, Exporter> exporters;

    public ReportExportService(MealReportService reportService, List<Exporter> exporters) {
        this.reportService = reportService;
        this.exporters = exporters.stream()
                .collect(Collectors.toMap(e -> e.format().toLowerCase(Locale.ROOT), Function.identity()));
    }

    public ExportedFile exportWaste(YearMonth month, String format) {
        Exporter exporter = exporters.get(format.toLowerCase(Locale.ROOT));
        if (exporter == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported format. Use one of: " + String.join(", ", exporters.keySet().stream().sorted().toList()));
        }
        return new WasteReport(reportService.wasteReport(month), exporter).export();
    }
}
