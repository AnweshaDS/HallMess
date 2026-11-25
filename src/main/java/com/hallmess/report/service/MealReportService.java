package com.hallmess.report.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.exception.MealNotFoundException;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.report.dto.MealCountResponse;
import com.hallmess.report.dto.WasteReportResponse;
import com.hallmess.report.dto.WasteReportRow;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.TokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class MealReportService {

    private final MealRepository mealRepository;
    private final MealSelectionRepository selectionRepository;
    private final TokenService tokenService;
    private final Clock clock;

    public MealReportService(MealRepository mealRepository,
                             MealSelectionRepository selectionRepository,
                             TokenService tokenService,
                             Clock clock) {
        this.mealRepository = mealRepository;
        this.selectionRepository = selectionRepository;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MealCountResponse countsForMeal(Long mealId) {
        Meal meal = mealRepository.findById(mealId).orElseThrow(() -> new MealNotFoundException(mealId));
        return new MealCountResponse(
                meal.getId(),
                meal.getMealDate(),
                meal.getType(),
                meal.getStatus(),
                selectionRepository.countByMealIdAndStatus(mealId, SelectionStatus.OPTED_IN),
                selectionRepository.countByMealIdAndStatus(mealId, SelectionStatus.OPTED_OUT),
                tokenService.countUsedTokens(mealId));
    }

    /** Waste = opted in minus scanned, for meals of the month that are already in the past. */
    @Transactional(readOnly = true)
    public WasteReportResponse wasteReport(YearMonth month) {
        LocalDate today = LocalDate.now(clock);
        List<WasteReportRow> rows = mealRepository
                .findByMealDateBetweenOrderByMealDateAscTypeAsc(month.atDay(1), month.atEndOfMonth())
                .stream()
                .filter(meal -> meal.getMealDate().isBefore(today))
                .map(this::toRow)
                .toList();

        return new WasteReportResponse(
                month.toString(),
                rows,
                rows.stream().mapToLong(WasteReportRow::optedIn).sum(),
                rows.stream().mapToLong(WasteReportRow::scanned).sum(),
                rows.stream().mapToLong(WasteReportRow::wasted).sum());
    }

    private WasteReportRow toRow(Meal meal) {
        long optedIn = selectionRepository.countByMealIdAndStatus(meal.getId(), SelectionStatus.OPTED_IN);
        long scanned = tokenService.countUsedTokens(meal.getId());
        return new WasteReportRow(meal.getId(), meal.getMealDate(), meal.getType(),
                optedIn, scanned, Math.max(optedIn - scanned, 0));
    }
}
