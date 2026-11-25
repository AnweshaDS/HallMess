package com.hallmess.selection.dto;

import com.hallmess.selection.entity.MealOffPeriod;

import java.time.LocalDate;

public record MealOffPeriodResponse(Long id, Long residentId, LocalDate startDate, LocalDate endDate, String reason) {

    public static MealOffPeriodResponse from(MealOffPeriod period) {
        return new MealOffPeriodResponse(period.getId(), period.getResidentId(),
                period.getStartDate(), period.getEndDate(), period.getReason());
    }
}
