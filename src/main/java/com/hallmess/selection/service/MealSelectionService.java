package com.hallmess.selection.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.exception.MealNotFoundException;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.selection.dto.SelectionResponse;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealOffPeriodRepository;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.TokenService;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.repository.ResidentRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class MealSelectionService {

    private final MealSelectionRepository selectionRepository;
    private final MealRepository mealRepository;
    private final MealOffPeriodRepository mealOffPeriodRepository;
    private final ResidentRepository residentRepository;
    private final TokenService tokenService;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    public MealSelectionService(MealSelectionRepository selectionRepository,
                                MealRepository mealRepository,
                                MealOffPeriodRepository mealOffPeriodRepository,
                                ResidentRepository residentRepository,
                                TokenService tokenService,
                                Clock clock,
                                MeterRegistry meterRegistry) {
        this.selectionRepository = selectionRepository;
        this.mealRepository = mealRepository;
        this.mealOffPeriodRepository = mealOffPeriodRepository;
        this.residentRepository = residentRepository;
        this.tokenService = tokenService;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public SelectionResponse select(Long residentId, Long mealId, SelectionStatus status) {
        Resident resident = residentRepository.findById(residentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Resident not found: " + residentId));
        if (!resident.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Resident account is not active");
        }

        Meal meal = mealRepository.findById(mealId).orElseThrow(() -> new MealNotFoundException(mealId));

        LocalDateTime now = LocalDateTime.now(clock);
        if (meal.getStatus() != MealStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This meal is no longer open for selection");
        }
        if (!now.isBefore(meal.getCutoffTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The cutoff time for this meal has passed");
        }

        // Opting out during a meal-off period is harmless, so only opt-in is blocked.
        if (status == SelectionStatus.OPTED_IN && isMealOff(residentId, meal)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This date falls inside your meal-off period");
        }

        MealSelection selection = selectionRepository.findByResidentIdAndMealId(residentId, mealId)
                .map(existing -> {
                    existing.setStatus(status);
                    existing.setUpdatedAt(now);
                    return existing;
                })
                .orElseGet(() -> selectionRepository.save(new MealSelection(residentId, meal, status, now)));

        // Token code expects the selection to be saved (and OPTED_IN) first; same transaction.
        if (status == SelectionStatus.OPTED_IN) {
            tokenService.issueToken(selection.getId());
            meterRegistry.counter("meal.opt.in").increment();
        } else {
            tokenService.revokeToken(selection.getId());
        }
        return SelectionResponse.from(selection);
    }

    @Transactional(readOnly = true)
    public List<SelectionResponse> findForResident(Long residentId) {
        if (!residentRepository.existsById(residentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resident not found: " + residentId);
        }
        return selectionRepository.findByResidentId(residentId).stream()
                .sorted(Comparator.comparing((MealSelection s) -> s.getMeal().getMealDate())
                        .thenComparing(s -> s.getMeal().getType()))
                .map(SelectionResponse::from)
                .toList();
    }

    private boolean isMealOff(Long residentId, Meal meal) {
        return mealOffPeriodRepository
                .existsByResidentIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        residentId, meal.getMealDate(), meal.getMealDate());
    }
}