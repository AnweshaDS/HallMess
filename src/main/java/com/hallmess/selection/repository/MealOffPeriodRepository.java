package com.hallmess.selection.repository;

import com.hallmess.selection.entity.MealOffPeriod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface MealOffPeriodRepository extends JpaRepository<MealOffPeriod, Long> {

    List<MealOffPeriod> findByResidentId(Long residentId);

    // true when the given date falls inside any meal-off period of this resident
    boolean existsByResidentIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long residentId, LocalDate date, LocalDate sameDate);
}