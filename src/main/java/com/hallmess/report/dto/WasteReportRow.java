package com.hallmess.report.dto;

import com.hallmess.meal.entity.MealType;

import java.time.LocalDate;

public record WasteReportRow(
        Long mealId,
        LocalDate mealDate,
        MealType type,
        long optedIn,
        long scanned,
        long wasted
) {
}
