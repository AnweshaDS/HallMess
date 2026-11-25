package com.hallmess.meal.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.entity.MealType;
import com.hallmess.meal.repository.MealRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MealLockServiceTest {

    // "now" is fixed at 2026-11-30 10:00
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 10, 0);

    @Mock private MealRepository mealRepository;

    private MealLockService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneId.of("UTC"));
        service = new MealLockService(mealRepository, clock);
    }

    @Test
    void lockExpiredMeals_locksMealsPastCutoffAndReturnsCount() {
        Meal meal = new Meal(LocalDate.of(2026, 12, 1), MealType.LUNCH, new BigDecimal("60.00"),
                LocalDateTime.of(2026, 11, 30, 9, 0));
        when(mealRepository.findByStatusAndCutoffTimeBefore(MealStatus.OPEN, NOW)).thenReturn(List.of(meal));

        int locked = service.lockExpiredMeals();

        assertEquals(1, locked);
        assertEquals(MealStatus.LOCKED, meal.getStatus());
    }

    @Test
    void lockExpiredMeals_nothingExpired_returnsZero() {
        when(mealRepository.findByStatusAndCutoffTimeBefore(MealStatus.OPEN, NOW)).thenReturn(List.of());

        assertEquals(0, service.lockExpiredMeals());
    }
}
