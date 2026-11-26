package com.hallmess.token.dto;

import com.hallmess.meal.entity.MealType;

import java.time.LocalDate;

/** What the staff scanner shows after a scan. tokenType is MEAL or GUEST. */
public record ScanResult(ScanOutcome outcome,
                         String message,
                         String tokenType,
                         Long residentId,
                         String guestName,
                         LocalDate mealDate,
                         MealType mealType) {

    public static ScanResult accepted(String tokenType, Long residentId, String guestName,
                                      LocalDate mealDate, MealType mealType) {
        return new ScanResult(ScanOutcome.VALID, "Token accepted", tokenType,
                residentId, guestName, mealDate, mealType);
    }

    public static ScanResult rejected(ScanOutcome outcome, String message) {
        return new ScanResult(outcome, message, null, null, null, null, null);
    }
}