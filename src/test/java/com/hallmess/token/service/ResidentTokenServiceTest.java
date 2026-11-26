package com.hallmess.token.service;

import com.hallmess.common.exception.ConflictException;
import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.entity.MealType;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.token.dto.GuestTokenRequest;
import com.hallmess.token.dto.GuestTokenResponse;
import com.hallmess.token.dto.TokenResponse;
import com.hallmess.token.entity.GuestToken;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import com.hallmess.token.factory.TokenFactory;
import com.hallmess.token.qr.QrGenerator;
import com.hallmess.token.repository.GuestTokenRepository;
import com.hallmess.token.repository.MealTokenRepository;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.repository.ResidentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResidentTokenServiceTest {

    // 04:00 UTC is 10:00 in Dhaka
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-22T04:00:00Z"), ZoneId.of("Asia/Dhaka"));
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 22);
    private static final Long USER_ID = 5L;
    private static final Long RESIDENT_ID = 7L;
    private static final Long OTHER_RESIDENT_ID = 8L;
    private static final MealType ANY_TYPE = MealType.values()[0];

    private ResidentRepository residentRepository;
    private MealTokenRepository mealTokenRepository;
    private GuestTokenRepository guestTokenRepository;
    private MealRepository mealRepository;
    private QrGenerator qrGenerator;
    private ResidentTokenService service;

    @BeforeEach
    void setUp() {
        residentRepository = mock(ResidentRepository.class);
        mealTokenRepository = mock(MealTokenRepository.class);
        guestTokenRepository = mock(GuestTokenRepository.class);
        mealRepository = mock(MealRepository.class);
        qrGenerator = mock(QrGenerator.class);

        Resident resident = mock(Resident.class);
        when(resident.getId()).thenReturn(RESIDENT_ID);
        when(residentRepository.findByUserId(USER_ID)).thenReturn(Optional.of(resident));

        service = new ResidentTokenService(residentRepository, mealTokenRepository, guestTokenRepository,
                mealRepository, new TokenFactory(FIXED_CLOCK), qrGenerator, FIXED_CLOCK);
    }

    private Meal meal(LocalDateTime cutoff) {
        return new Meal(TODAY, ANY_TYPE, new BigDecimal("60.00"), cutoff);
    }

    private MealToken tokenOf(Long residentId, String code) {
        Meal meal = meal(LocalDateTime.of(2026, 11, 22, 8, 0));
        MealSelection selection = new MealSelection(residentId, meal, SelectionStatus.OPTED_IN,
                LocalDateTime.of(2026, 11, 21, 18, 0));
        return new MealToken(selection, code, LocalDateTime.of(2026, 11, 21, 18, 0));
    }

    @Test
    void findMyTokens_returnsTheResidentsTokensForTheDate() {
        MealToken token = tokenOf(RESIDENT_ID, "code1");
        when(mealTokenRepository.findByResidentIdAndMealDate(RESIDENT_ID, TODAY)).thenReturn(List.of(token));

        List<TokenResponse> result = service.findMyTokens(USER_ID, TODAY);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).code()).isEqualTo("code1");
        assertThat(result.get(0).status()).isEqualTo(TokenStatus.ISSUED);
        assertThat(result.get(0).mealDate()).isEqualTo(TODAY);
    }

    @Test
    void findMyTokens_defaultsToTodayWhenNoDateIsGiven() {
        when(mealTokenRepository.findByResidentIdAndMealDate(RESIDENT_ID, TODAY)).thenReturn(List.of());

        List<TokenResponse> result = service.findMyTokens(USER_ID, null);

        assertThat(result).isEmpty();
        verify(mealTokenRepository).findByResidentIdAndMealDate(RESIDENT_ID, TODAY);
    }

    @Test
    void findMyTokens_failsWhenTheAccountHasNoResidentProfile() {
        when(residentRepository.findByUserId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findMyTokens(99L, TODAY))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void mealTokenQr_returnsPngForTheResidentsOwnToken() {
        MealToken token = tokenOf(RESIDENT_ID, "code1");
        byte[] png = new byte[]{1, 2, 3};
        when(mealTokenRepository.findById(10L)).thenReturn(Optional.of(token));
        when(qrGenerator.generatePng(eq("code1"), anyInt())).thenReturn(png);

        byte[] result = service.mealTokenQr(USER_ID, 10L);

        assertThat(result).isEqualTo(png);
    }

    @Test
    void mealTokenQr_hidesTokensOfOtherResidents() {
        MealToken token = tokenOf(OTHER_RESIDENT_ID, "code1");
        when(mealTokenRepository.findById(10L)).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.mealTokenQr(USER_ID, 10L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void mealTokenQr_rejectsATokenThatIsNoLongerActive() {
        MealToken token = tokenOf(RESIDENT_ID, "code1");
        token.setStatus(TokenStatus.USED);
        when(mealTokenRepository.findById(10L)).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.mealTokenQr(USER_ID, 10L))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createGuestToken_savesATokenWithTheMealPrice() {
        Meal meal = meal(LocalDateTime.of(2026, 11, 22, 12, 0));
        when(mealRepository.findById(3L)).thenReturn(Optional.of(meal));
        when(guestTokenRepository.save(any(GuestToken.class))).thenAnswer(inv -> inv.getArgument(0));

        GuestTokenResponse response = service.createGuestToken(USER_ID, new GuestTokenRequest(3L, "Rahim"));

        assertThat(response.guestName()).isEqualTo("Rahim");
        assertThat(response.price()).isEqualByComparingTo("60.00");
        assertThat(response.status()).isEqualTo(TokenStatus.ISSUED);
        assertThat(response.code()).hasSize(32);
    }

    @Test
    void createGuestToken_rejectsAfterTheCutoff() {
        Meal meal = meal(LocalDateTime.of(2026, 11, 22, 9, 0));
        when(mealRepository.findById(3L)).thenReturn(Optional.of(meal));

        assertThatThrownBy(() -> service.createGuestToken(USER_ID, new GuestTokenRequest(3L, "Rahim")))
                .isInstanceOf(ConflictException.class);
        verify(guestTokenRepository, never()).save(any(GuestToken.class));
    }

    @Test
    void createGuestToken_rejectsAMealThatIsNoLongerOpen() {
        Meal meal = meal(LocalDateTime.of(2026, 11, 22, 12, 0));
        meal.setStatus(MealStatus.LOCKED);
        when(mealRepository.findById(3L)).thenReturn(Optional.of(meal));

        assertThatThrownBy(() -> service.createGuestToken(USER_ID, new GuestTokenRequest(3L, "Rahim")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createGuestToken_failsForAnUnknownMeal() {
        when(mealRepository.findById(3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createGuestToken(USER_ID, new GuestTokenRequest(3L, "Rahim")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void guestTokenQr_hidesGuestTokensOfOtherResidents() {
        Meal meal = meal(LocalDateTime.of(2026, 11, 22, 12, 0));
        GuestToken token = new GuestToken(OTHER_RESIDENT_ID, meal, "Rahim", "g1",
                new BigDecimal("60.00"), LocalDateTime.of(2026, 11, 22, 9, 0));
        when(guestTokenRepository.findById(4L)).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.guestTokenQr(USER_ID, 4L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}