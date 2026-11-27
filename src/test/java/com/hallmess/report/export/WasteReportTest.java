package com.hallmess.report.export;

import com.hallmess.meal.entity.MealType;
import com.hallmess.report.dto.ExportedFile;
import com.hallmess.report.dto.WasteReportResponse;
import com.hallmess.report.dto.WasteReportRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WasteReportTest {

    @Mock private Exporter exporter;
    @Captor private ArgumentCaptor<List<List<String>>> rowsCaptor;

    private WasteReportResponse data() {
        return new WasteReportResponse("2026-12",
                List.of(new WasteReportRow(5L, LocalDate.of(2026, 12, 5), MealType.LUNCH, 40, 35, 5)),
                40, 35, 5);
    }

    @Test
    void export_delegatesToTheExporterWithTitleColumnsAndRows() {
        when(exporter.export(any(), any(), any())).thenReturn(new byte[]{1, 2, 3});
        when(exporter.contentType()).thenReturn("text/csv");
        when(exporter.format()).thenReturn("csv");

        ExportedFile file = new WasteReport(data(), exporter).export();

        verify(exporter).export(eq("Food waste report 2026-12"),
                eq(List.of("Date", "Meal", "Opted in", "Scanned", "Wasted")), rowsCaptor.capture());
        assertEquals(List.of("2026-12-05", "LUNCH", "40", "35", "5"), rowsCaptor.getValue().get(0));
        assertArrayEquals(new byte[]{1, 2, 3}, file.content());
        assertEquals("waste-report-2026-12.csv", file.fileName());
        assertEquals("text/csv", file.contentType());
    }

    @Test
    void export_appendsATotalRow() {
        when(exporter.export(any(), any(), any())).thenReturn(new byte[0]);
        when(exporter.contentType()).thenReturn("application/pdf");
        when(exporter.format()).thenReturn("pdf");

        new WasteReport(data(), exporter).export();

        verify(exporter).export(any(), any(), rowsCaptor.capture());
        List<List<String>> rows = rowsCaptor.getValue();
        assertEquals(2, rows.size());
        assertEquals(List.of("Total", "", "40", "35", "5"), rows.get(1));
    }
}
