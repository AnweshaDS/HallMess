package com.hallmess.meal.scheduler;

import com.hallmess.meal.service.MealLockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// @EnableScheduling is safe to repeat if another module already enables it.
@Component
@EnableScheduling
public class MealLockScheduler {

    private static final Logger log = LoggerFactory.getLogger(MealLockScheduler.class);

    private final MealLockService mealLockService;

    public MealLockScheduler(MealLockService mealLockService) {
        this.mealLockService = mealLockService;
    }

    @Scheduled(fixedDelayString = "${app.meal-lock.interval-ms:60000}")
    public void lockMealsPastCutoff() {
        int locked = mealLockService.lockExpiredMeals();
        if (locked > 0) {
            log.info("Locked {} meal(s) past their cutoff", locked);
        }
    }
}
