package com.hallmess.token;

import com.hallmess.token.dto.UsedGuestMealView;
import com.hallmess.token.dto.UsedMealView;

import java.time.LocalDate;
import java.util.List;

/** Read-only view of scanned meals, used by billing. Both dates are inclusive. */
public interface TokenUsageService {

    List<UsedMealView> findUsedMeals(Long residentId, LocalDate from, LocalDate to);

    List<UsedGuestMealView> findUsedGuestMeals(Long residentId, LocalDate from, LocalDate to);
}