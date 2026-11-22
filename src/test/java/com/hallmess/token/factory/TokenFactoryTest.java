package com.hallmess.token.factory;

import com.hallmess.meal.entity.Meal;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.token.entity.GuestToken;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TokenFactoryTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-22T04:00:00Z"), ZoneId.of("Asia/Dhaka"));

    private final TokenFactory factory = new TokenFactory(FIXED_CLOCK);

    @Test
    void createMealToken_startsIssuedWithClockTimeAndCode() {
        MealSelection selection = mock(MealSelection.class);

        MealToken token = factory.createMealToken(selection);

        assertThat(token.getSelection()).isSameAs(selection);
        assertThat(token.getStatus()).isEqualTo(TokenStatus.ISSUED);
        assertThat(token.getIssuedAt()).isEqualTo(LocalDateTime.of(2026, 11, 22, 10, 0));
        assertThat(token.getCode()).hasSize(32);
        assertThat(token.getUsedAt()).isNull();
    }

    @Test
    void createMealToken_generatesDifferentCodesEachTime() {
        MealSelection selection = mock(MealSelection.class);

        MealToken first = factory.createMealToken(selection);
        MealToken second = factory.createMealToken(selection);

        assertThat(first.getCode()).isNotEqualTo(second.getCode());
    }

    @Test
    void createMealToken_rejectsNullSelection() {
        assertThatThrownBy(() -> factory.createMealToken(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createGuestToken_copiesMealPriceAndTrimsName() {
        Meal meal = mock(Meal.class);
        when(meal.getPrice()).thenReturn(new BigDecimal("60.00"));

        GuestToken token = factory.createGuestToken(7L, meal, "  Rahim  ");

        assertThat(token.getResidentId()).isEqualTo(7L);
        assertThat(token.getMeal()).isSameAs(meal);
        assertThat(token.getGuestName()).isEqualTo("Rahim");
        assertThat(token.getPrice()).isEqualByComparingTo("60.00");
        assertThat(token.getStatus()).isEqualTo(TokenStatus.ISSUED);
        assertThat(token.getCode()).hasSize(32);
    }

    @Test
    void createGuestToken_rejectsBlankGuestName() {
        Meal meal = mock(Meal.class);

        assertThatThrownBy(() -> factory.createGuestToken(7L, meal, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createGuestToken_rejectsMissingMeal() {
        assertThatThrownBy(() -> factory.createGuestToken(7L, null, "Rahim"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}