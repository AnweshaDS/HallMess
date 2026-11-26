package com.hallmess.report.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealType;
import com.hallmess.meal.exception.MealNotFoundException;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.report.dto.MealCountResponse;
import com.hallmess.report.dto.WasteReportResponse;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MealReportServiceTest {

    @Mock private MealRepository mealRepository;
    @Mock private MealSelectionRepository selectionRepository;
    @Mock private TokenService tokenService;

    private MealReportService service;

    @BeforeEach
    void setUp() {
        // "today" is fixed at 2026-12-10
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneId.of("UTC"));
        service = new MealReportService(mealRepository, selectionRepository, tokenService, clock);
    }

    private Meal meal(long id, String date, MealType type) {
        LocalDate mealDate = LocalDate.parse(date);
        Meal meal = new Meal(mealDate, type, new BigDecimal("60.00"), mealDate.minusDays(1).atTime(20, 0));
        ReflectionTestUtils.setField(meal, "id", id);
        return meal;
    }

    @Test
    void countsForMeal_returnsOptedInOutAndScanned() {
        when(mealRepository.findById(5L)).thenReturn(Optional.of(meal(5L, "2026-12-05", MealType.LUNCH)));
        when(selectionRepository.countByMealIdAndStatus(5L, SelectionStatus.OPTED_IN)).thenReturn(40L);
        when(selectionRepository.countByMealIdAndStatus(5L, SelectionStatus.OPTED_OUT)).thenReturn(10L);
        when(tokenService.countUsedTokens(5L)).thenReturn(35L);

        MealCountResponse response = service.countsForMeal(5L);

        assertEquals(40L, response.optedIn());
        assertEquals(10L, response.optedOut());
        assertEquals(35L, response.scanned());
    }

    @Test
    void countsForMeal_unknownMeal_throwsNotFound() {
        when(mealRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(MealNotFoundException.class, () -> service.countsForMeal(99L));
    }

    @Test
    void wasteReport_isOptedInMinusScannedForPastMeals() {
        when(mealRepository.findByMealDateBetweenOrderByMealDateAscTypeAsc(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(meal(5L, "2026-12-05", MealType.LUNCH),
                        meal(6L, "2026-12-06", MealType.DINNER)));
        when(selectionRepository.countByMealIdAndStatus(5L, SelectionStatus.OPTED_IN)).thenReturn(40L);
        when(tokenService.countUsedTokens(5L)).thenReturn(35L);
        when(selectionRepository.countByMealIdAndStatus(6L, SelectionStatus.OPTED_IN)).thenReturn(30L);
        when(tokenService.countUsedTokens(6L)).thenReturn(30L);

        WasteReportResponse report = service.wasteReport(YearMonth.of(2026, 12));

        assertEquals("2026-12", report.month());
        assertEquals(2, report.rows().size());
        assertEquals(5L, report.rows().get(0).wasted());
        assertEquals(0L, report.rows().get(1).wasted());
        assertEquals(70L, report.totalOptedIn());
        assertEquals(65L, report.totalScanned());
        assertEquals(5L, report.totalWasted());
    }

    @Test
    void wasteReport_skipsTodayAndFutureMeals() {
        when(mealRepository.findByMealDateBetweenOrderByMealDateAscTypeAsc(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(meal(7L, "2026-12-10", MealType.LUNCH),
                        meal(8L, "2026-12-20", MealType.LUNCH)));

        WasteReportResponse report = service.wasteReport(YearMonth.of(2026, 12));

        assertEquals(0, report.rows().size());
        assertEquals(0L, report.totalWasted());
    }

    @Test
    void wasteReport_wastedIsNeverNegative() {
        when(mealRepository.findByMealDateBetweenOrderByMealDateAscTypeAsc(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(meal(5L, "2026-12-05", MealType.LUNCH)));
        when(selectionRepository.countByMealIdAndStatus(5L, SelectionStatus.OPTED_IN)).thenReturn(3L);
        when(tokenService.countUsedTokens(5L)).thenReturn(5L);

        WasteReportResponse report = service.wasteReport(YearMonth.of(2026, 12));

        assertEquals(0L, report.rows().get(0).wasted());
    }
}
