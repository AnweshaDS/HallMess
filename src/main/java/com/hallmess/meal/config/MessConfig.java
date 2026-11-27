package com.hallmess.meal.config;

/**
 * Singleton holding the mess-wide rules. The constructor is private, so the only instance is the one
 * created by getInstance(), and every service reads the same values.
 */
public final class MessConfig {

    private static MessConfig instance;

    private final int maxMealOffDays;

    private MessConfig() {
        this.maxMealOffDays = 60;
    }

    public static synchronized MessConfig getInstance() {
        if (instance == null) {
            instance = new MessConfig();
        }
        return instance;
    }

    /** Longest meal-off period a resident may request, in days. */
    public int maxMealOffDays() {
        return maxMealOffDays;
    }
}