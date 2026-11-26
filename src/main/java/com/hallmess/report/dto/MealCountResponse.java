package com.hallmess.report.dto;

import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.entity.MealType;

import java.time.LocalDate;

public record MealCountResponse(
        Long mealId,
        LocalDate mealDate,
        MealType type,
        MealStatus status,
        long optedIn,
        long optedOut,
        long scanned
) {
}