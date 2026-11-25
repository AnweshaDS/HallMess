package com.hallmess.token.dto;

import com.hallmess.meal.entity.MealType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A guest meal that staff have scanned (token status USED). Read by billing. */
public record UsedGuestMealView(LocalDate mealDate, MealType mealType, BigDecimal price) {
}