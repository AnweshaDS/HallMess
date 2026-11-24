package com.hallmess.token.dto;

import com.hallmess.meal.entity.MealType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A resident meal that staff have scanned (token status USED). Read by billing. */
public record UsedMealView(LocalDate mealDate, MealType mealType, BigDecimal price) {
}
