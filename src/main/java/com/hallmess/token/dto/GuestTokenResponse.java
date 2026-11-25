package com.hallmess.token.dto;

import com.hallmess.meal.entity.MealType;
import com.hallmess.token.entity.TokenStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GuestTokenResponse(Long id,
                                 String code,
                                 String guestName,
                                 TokenStatus status,
                                 BigDecimal price,
                                 LocalDate mealDate,
                                 MealType mealType) {
}
