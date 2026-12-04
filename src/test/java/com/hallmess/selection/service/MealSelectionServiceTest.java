package com.hallmess.selection.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.entity.MealType;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.selection.dto.SelectionResponse;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealOffPeriodRepository;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.TokenService;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.repository.ResidentRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MealSelectionServiceTest {

    private static final LocalDate MEAL_DATE = LocalDate.of(2026, 12, 1);

    @Mock private MealSelectionRepository selectionRepository;
    @Mock private MealRepository mealRepository;
    @Mock private MealOffPeriodRepository mealOffPeriodRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private TokenService tokenService;

    private SimpleMeterRegistry meterRegistry;
    private MealSelectionService service;
    private Resident resident;

    @BeforeEach
    void setUp() {
        // "now" is fixed at 2026-11-30 10:00
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneId.of("UTC"));
        meterRegistry = new SimpleMeterRegistry();
        service = new MealSelectionService(selectionRepository, mealRepository,
                mealOffPeriodRepository, residentRepository, tokenService, clock, meterRegistry);
        resident = new Resident(null, "2207001", "101", "Hall A");
    }

    private Meal mealWithCutoff(LocalDateTime cutoff) {
        return new Meal(MEAL_DATE, MealType.LUNCH, new BigDecimal("60.00"), cutoff);
    }

    private void stubResidentAndMeal(Meal meal) {
        when(residentRepository.findById(1L)).thenReturn(Optional.of(resident));
        when(mealRepository.findById(10L)).thenReturn(Optional.of(meal));
    }

    @Test
    void optIn_beforeCutoff_savesSelectionAndIssuesToken() {
        stubResidentAndMeal(mealWithCutoff(LocalDateTime.of(2026, 11, 30, 20, 0)));
        when(mealOffPeriodRepository
                .existsByResidentIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(1L, MEAL_DATE, MEAL_DATE))
                .thenReturn(false);
        when(selectionRepository.findByResidentIdAndMealId(1L, 10L)).thenReturn(Optional.empty());
        when(selectionRepository.save(any(MealSelection.class))).thenAnswer(inv -> inv.getArgument(0));

        SelectionResponse response = service.select(1L, 10L, SelectionStatus.OPTED_IN);

        assertEquals(SelectionStatus.OPTED_IN, response.status());
        verify(tokenService).issueToken(any());
        verify(tokenService, never()).revokeToken(any());
        assertEquals(1.0, meterRegistry.counter("meal.opt.in").count());
    }

    @Test
    void optOut_existingSelection_updatesStatusAndRevokesToken() {
        Meal meal = mealWithCutoff(LocalDateTime.of(2026, 11, 30, 20, 0));
        stubResidentAndMeal(meal);
        MealSelection existing = new MealSelection(1L, meal, SelectionStatus.OPTED_IN,
                LocalDateTime.of(2026, 11, 29, 9, 0));
        when(selectionRepository.findByResidentIdAndMealId(1L, 10L)).thenReturn(Optional.of(existing));

        SelectionResponse response = service.select(1L, 10L, SelectionStatus.OPTED_OUT);

        assertEquals(SelectionStatus.OPTED_OUT, response.status());
        assertEquals(LocalDateTime.of(2026, 11, 30, 10, 0), existing.getUpdatedAt());
        verify(tokenService).revokeToken(any());
        verify(tokenService, never()).issueToken(any());
        verify(selectionRepository, never()).save(any());
        assertEquals(0.0, meterRegistry.counter("meal.opt.in").count());
    }

    @Test
    void select_afterCutoff_returnsConflictAndTouchesNothing() {
        stubResidentAndMeal(mealWithCutoff(LocalDateTime.of(2026, 11, 30, 9, 0)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.select(1L, 10L, SelectionStatus.OPTED_IN));

        assertEquals(409, ex.getStatusCode().value());
        verify(selectionRepository, never()).save(any());
        verifyNoInteractions(tokenService);
    }

    @Test
    void select_lockedMeal_returnsConflict() {
        Meal meal = mealWithCutoff(LocalDateTime.of(2026, 11, 30, 20, 0));
        meal.setStatus(MealStatus.LOCKED);
        stubResidentAndMeal(meal);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.select(1L, 10L, SelectionStatus.OPTED_IN));

        assertEquals(409, ex.getStatusCode().value());
        verifyNoInteractions(tokenService);
    }

    @Test
    void optIn_insideMealOffPeriod_returnsConflict() {
        stubResidentAndMeal(mealWithCutoff(LocalDateTime.of(2026, 11, 30, 20, 0)));
        when(mealOffPeriodRepository
                .existsByResidentIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(1L, MEAL_DATE, MEAL_DATE))
                .thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.select(1L, 10L, SelectionStatus.OPTED_IN));

        assertEquals(409, ex.getStatusCode().value());
        verify(selectionRepository, never()).save(any());
        verifyNoInteractions(tokenService);
    }

    @Test
    void select_unknownResident_returnsNotFound() {
        when(residentRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.select(1L, 10L, SelectionStatus.OPTED_IN));

        assertEquals(404, ex.getStatusCode().value());
        verifyNoInteractions(tokenService);
    }
}