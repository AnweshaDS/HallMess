package com.hallmess.report.service;

import com.hallmess.report.dto.ExportedFile;
import com.hallmess.report.dto.WasteReportResponse;
import com.hallmess.report.export.CsvExporter;
import com.hallmess.report.export.PdfExporter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportExportServiceTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    @Mock private MealReportService reportService;

    private ReportExportService service;

    @BeforeEach
    void setUp() {
        service = new ReportExportService(reportService, List.of(new CsvExporter(), new PdfExporter()));
    }

    private void stubReport() {
        when(reportService.wasteReport(DECEMBER)).thenReturn(new WasteReportResponse("2026-12", List.of(), 0, 0, 0));
    }

    @Test
    void exportWaste_csv_returnsCsvFile() {
        stubReport();

        ExportedFile file = service.exportWaste(DECEMBER, "csv");

        assertEquals("waste-report-2026-12.csv", file.fileName());
        assertEquals("text/csv", file.contentType());
    }

    @Test
    void exportWaste_formatIsCaseInsensitive() {
        stubReport();

        ExportedFile file = service.exportWaste(DECEMBER, "PDF");

        assertEquals("waste-report-2026-12.pdf", file.fileName());
        assertEquals("application/pdf", file.contentType());
    }

    @Test
    void exportWaste_unknownFormat_returnsBadRequestWithoutBuildingTheReport() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.exportWaste(DECEMBER, "xlsx"));

        assertEquals(400, ex.getStatusCode().value());
        verifyNoInteractions(reportService);
    }
}
