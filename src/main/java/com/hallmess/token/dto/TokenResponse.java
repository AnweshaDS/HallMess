package com.hallmess.token.dto;

import com.hallmess.meal.entity.MealType;
import com.hallmess.token.entity.TokenStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record TokenResponse(Long id,
                            String code,
                            TokenStatus status,
                            LocalDate mealDate,
                            MealType mealType,
                            LocalDateTime issuedAt) {
}