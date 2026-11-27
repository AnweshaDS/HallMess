package com.hallmess.report.controller;

import com.hallmess.report.dto.MealCountResponse;
import com.hallmess.report.dto.WasteReportResponse;
import com.hallmess.report.service.MealReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.YearMonth;

@RestController
@PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
@RequestMapping("/api/manager")
public class ManagerReportController {

    private final MealReportService reportService;

    public ManagerReportController(MealReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/meals/{mealId}/counts")
    public MealCountResponse counts(@PathVariable Long mealId) {
        return reportService.countsForMeal(mealId);
    }

    @GetMapping("/reports/waste")
    public WasteReportResponse waste(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return reportService.wasteReport(month);
    }
}
