package com.hallmess.token.service;

import com.hallmess.meal.entity.MealType;
import com.hallmess.token.dto.UsedGuestMealView;
import com.hallmess.token.dto.UsedMealView;
import com.hallmess.token.entity.TokenStatus;
import com.hallmess.token.repository.GuestTokenRepository;
import com.hallmess.token.repository.MealTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TokenUsageServiceImplTest {

    private static final LocalDate FIRST = LocalDate.of(2026, 11, 1);
    private static final LocalDate LAST = LocalDate.of(2026, 11, 30);
    private static final MealType ANY_TYPE = MealType.values()[0];

    private MealTokenRepository mealTokenRepository;
    private GuestTokenRepository guestTokenRepository;
    private TokenUsageServiceImpl service;

    @BeforeEach
    void setUp() {
        mealTokenRepository = mock(MealTokenRepository.class);
        guestTokenRepository = mock(GuestTokenRepository.class);
        service = new TokenUsageServiceImpl(mealTokenRepository, guestTokenRepository);
    }

    @Test
    void findUsedMeals_queriesUsedTokensForTheWholeRange() {
        List<UsedMealView> expected = List.of(new UsedMealView(FIRST, ANY_TYPE, new BigDecimal("50.00")));
        when(mealTokenRepository.findUsedMeals(7L, TokenStatus.USED, FIRST, LAST)).thenReturn(expected);

        assertThat(service.findUsedMeals(7L, FIRST, LAST)).isEqualTo(expected);
    }

    @Test
    void findUsedGuestMeals_queriesUsedGuestTokensForTheWholeRange() {
        List<UsedGuestMealView> expected = List.of(new UsedGuestMealView(LAST, ANY_TYPE, new BigDecimal("60.00")));
        when(guestTokenRepository.findUsedGuestMeals(7L, TokenStatus.USED, FIRST, LAST)).thenReturn(expected);

        assertThat(service.findUsedGuestMeals(7L, FIRST, LAST)).isEqualTo(expected);
    }

    @Test
    void findUsedMeals_acceptsASingleDayRange() {
        when(mealTokenRepository.findUsedMeals(7L, TokenStatus.USED, FIRST, FIRST)).thenReturn(List.of());

        assertThat(service.findUsedMeals(7L, FIRST, FIRST)).isEmpty();
    }

    @Test
    void findUsedMeals_rejectsReversedRange() {
        assertThatThrownBy(() -> service.findUsedMeals(7L, LAST, FIRST))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findUsedGuestMeals_rejectsMissingResident() {
        assertThatThrownBy(() -> service.findUsedGuestMeals(null, FIRST, LAST))
                .isInstanceOf(IllegalArgumentException.class);
    }
}