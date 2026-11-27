package com.hallmess.selection.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealType;
import com.hallmess.selection.dto.MealOffPeriodRequest;
import com.hallmess.selection.dto.MealOffPeriodResponse;
import com.hallmess.selection.entity.MealOffPeriod;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealOffPeriodRepository;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.TokenService;
import com.hallmess.user.repository.ResidentRepository;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MealOffPeriodServiceTest {

    @Mock private MealOffPeriodRepository periodRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private MealSelectionRepository selectionRepository;
    @Mock private TokenService tokenService;

    private MealOffPeriodService service;

    @BeforeEach
    void setUp() {
        // "today" is fixed at 2026-11-30
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneId.of("UTC"));
        service = new MealOffPeriodService(periodRepository, residentRepository,
                selectionRepository, tokenService, clock);
    }

    private void residentExists() {
        when(residentRepository.existsById(1L)).thenReturn(true);
    }

    private MealOffPeriodRequest request(String start, String end) {
        return new MealOffPeriodRequest(LocalDate.parse(start), LocalDate.parse(end), "Going home");
    }

    @Test
    void create_validPeriod_savesAndReturnsIt() {
        residentExists();
        when(periodRepository.save(any(MealOffPeriod.class))).thenAnswer(inv -> inv.getArgument(0));

        MealOffPeriodResponse response = service.create(1L, request("2026-12-05", "2026-12-08"));

        assertEquals(LocalDate.of(2026, 12, 5), response.startDate());
        assertEquals(1L, response.residentId());
    }

    @Test
    void create_endBeforeStart_returnsBadRequest() {
        residentExists();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.create(1L, request("2026-12-08", "2026-12-05")));

        assertEquals(400, ex.getStatusCode().value());
        verify(periodRepository, never()).save(any());
    }

    @Test
    void create_startInThePast_returnsBadRequest() {
        residentExists();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.create(1L, request("2026-11-29", "2026-12-02")));

        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    void create_overlappingPeriod_returnsConflict() {
        residentExists();
        MealOffPeriod existing = new MealOffPeriod(1L, LocalDate.of(2026, 12, 6),
                LocalDate.of(2026, 12, 10), "Trip");
        when(periodRepository.findByResidentId(1L)).thenReturn(List.of(existing));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.create(1L, request("2026-12-05", "2026-12-08")));

        assertEquals(409, ex.getStatusCode().value());
        verify(periodRepository, never()).save(any());
    }

    @Test
    void create_optsOutOpenSelectionsInsideThePeriodAndRevokesTokens() {
        residentExists();
        when(periodRepository.save(any(MealOffPeriod.class))).thenAnswer(inv -> inv.getArgument(0));
        Meal meal = new Meal(LocalDate.of(2026, 12, 6), MealType.DINNER, new BigDecimal("60.00"),
                LocalDateTime.of(2026, 12, 5, 20, 0));
        MealSelection selection = new MealSelection(1L, meal, SelectionStatus.OPTED_IN,
                LocalDateTime.of(2026, 11, 29, 9, 0));
        when(selectionRepository.findByResidentAndStatusAndMealDateBetween(
                1L, SelectionStatus.OPTED_IN, LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 8)))
                .thenReturn(List.of(selection));

        service.create(1L, request("2026-12-05", "2026-12-08"));

        assertEquals(SelectionStatus.OPTED_OUT, selection.getStatus());
        verify(tokenService).revokeToken(any());
    }

    @Test
    void delete_periodOfAnotherResident_returnsNotFound() {
        MealOffPeriod others = new MealOffPeriod(2L, LocalDate.of(2026, 12, 5),
                LocalDate.of(2026, 12, 8), "Trip");
        when(periodRepository.findById(5L)).thenReturn(Optional.of(others));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.delete(1L, 5L));

        assertEquals(404, ex.getStatusCode().value());
        verify(periodRepository, never()).delete(any());
    }
    @Test
    void create_periodLongerThanTheConfiguredMaximum_returnsBadRequest() {
        residentExists();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.create(1L, request("2026-12-05", "2030-01-01")));

        assertEquals(400, ex.getStatusCode().value());
        verify(periodRepository, never()).save(any());
    }
}
