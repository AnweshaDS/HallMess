package com.hallmess.selection.dto;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealType;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SelectionResponse(
        Long id,
        Long residentId,
        Long mealId,
        LocalDate mealDate,
        MealType mealType,
        SelectionStatus status,
        LocalDateTime updatedAt
) {

    public static SelectionResponse from(MealSelection selection) {
        Meal meal = selection.getMeal();
        return new SelectionResponse(selection.getId(), selection.getResidentId(), meal.getId(),
                meal.getMealDate(), meal.getType(), selection.getStatus(), selection.getUpdatedAt());
    }
}