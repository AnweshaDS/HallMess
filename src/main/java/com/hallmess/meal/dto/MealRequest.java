package com.hallmess.meal.dto;

import com.hallmess.meal.entity.MealType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

public record MealRequest(
        @NotNull LocalDate mealDate,
        @NotNull MealType type,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotNull LocalDateTime cutoffTime,
        @NotEmpty Set<@NotNull Long> menuItemIds
) {
}
