package com.hallmess.meal.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.repository.MealRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class MealLockService {

    private final MealRepository mealRepository;
    private final Clock clock;

    public MealLockService(MealRepository mealRepository, Clock clock) {
        this.mealRepository = mealRepository;
        this.clock = clock;
    }

    /** Locks every OPEN meal whose cutoff has passed and returns how many were locked. */
    @Transactional
    public int lockExpiredMeals() {
        List<Meal> expired = mealRepository.findByStatusAndCutoffTimeBefore(
                MealStatus.OPEN, LocalDateTime.now(clock));
        expired.forEach(meal -> meal.setStatus(MealStatus.LOCKED));
        return expired.size();
    }
}