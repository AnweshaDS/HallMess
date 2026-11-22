package com.hallmess.token.factory;

import com.hallmess.meal.entity.Meal;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.token.entity.GuestToken;
import com.hallmess.token.entity.MealToken;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Factory pattern: the single place that knows how to build each kind of token
 * (initial status, unique code, timestamps), so services never construct tokens directly.
 */
@Component
public class TokenFactory {

    private final Clock clock;

    public TokenFactory(Clock clock) {
        this.clock = clock;
    }

    public MealToken createMealToken(MealSelection selection) {
        if (selection == null) {
            throw new IllegalArgumentException("selection is required");
        }
        return new MealToken(selection, newCode(), LocalDateTime.now(clock));
    }

    public GuestToken createGuestToken(Long residentId, Meal meal, String guestName) {
        if (residentId == null) {
            throw new IllegalArgumentException("residentId is required");
        }
        if (meal == null) {
            throw new IllegalArgumentException("meal is required");
        }
        if (guestName == null || guestName.isBlank()) {
            throw new IllegalArgumentException("guestName is required");
        }
        return new GuestToken(residentId, meal, guestName.trim(), newCode(),
                meal.getPrice(), LocalDateTime.now(clock));
    }

    /** Returns a new unique token code (32 hex characters). */
    public String newCode() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
