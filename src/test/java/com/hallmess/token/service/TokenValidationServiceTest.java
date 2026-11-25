package com.hallmess.token.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealType;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.token.dto.ScanOutcome;
import com.hallmess.token.dto.ScanResult;
import com.hallmess.token.entity.GuestToken;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import com.hallmess.token.repository.GuestTokenRepository;
import com.hallmess.token.repository.MealTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TokenValidationServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-22T04:00:00Z"), ZoneId.of("Asia/Dhaka"));
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 22);
    private static final Long STAFF_ID = 99L;
    private static final MealType ANY_TYPE = MealType.values()[0];

    private MealTokenRepository mealTokenRepository;
    private GuestTokenRepository guestTokenRepository;
    private TokenValidationService service;

    @BeforeEach
    void setUp() {
        mealTokenRepository = mock(MealTokenRepository.class);
        guestTokenRepository = mock(GuestTokenRepository.class);
        service = new TokenValidationService(mealTokenRepository, guestTokenRepository, FIXED_CLOCK);
    }

    private Meal mealOn(LocalDate date) {
        Meal meal = mock(Meal.class);
        when(meal.getMealDate()).thenReturn(date);
        when(meal.getType()).thenReturn(ANY_TYPE);
        return meal;
    }

    private MealToken mealToken(TokenStatus status, LocalDate mealDate) {
        Meal meal = mealOn(mealDate);
        MealSelection selection = mock(MealSelection.class);
        when(selection.getMeal()).thenReturn(meal);
        when(selection.getResidentId()).thenReturn(7L);
        MealToken token = mock(MealToken.class);
        when(token.getId()).thenReturn(1L);
        when(token.getStatus()).thenReturn(status);
        when(token.getSelection()).thenReturn(selection);
        return token;
    }

    private void stubMarkUsed(int rows) {
        when(mealTokenRepository.markUsed(eq(1L), eq(TokenStatus.ISSUED), eq(TokenStatus.USED),
                any(LocalDateTime.class), eq(STAFF_ID))).thenReturn(rows);
    }

    @Test
    void validate_acceptsIssuedTokenForToday() {
        MealToken token = mealToken(TokenStatus.ISSUED, TODAY);
        when(mealTokenRepository.findByCode("abc")).thenReturn(Optional.of(token));
        stubMarkUsed(1);

        ScanResult result = service.validate("abc", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.VALID);
        assertThat(result.tokenType()).isEqualTo("MEAL");
        assertThat(result.residentId()).isEqualTo(7L);
        assertThat(result.mealDate()).isEqualTo(TODAY);
    }

    @Test
    void validate_trimsTheScannedCode() {
        MealToken token = mealToken(TokenStatus.ISSUED, TODAY);
        when(mealTokenRepository.findByCode("abc")).thenReturn(Optional.of(token));
        stubMarkUsed(1);

        ScanResult result = service.validate("  abc  ", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.VALID);
    }

    @Test
    void validate_rejectsUnknownCode() {
        ScanResult result = service.validate("nope", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.NOT_FOUND);
    }

    @Test
    void validate_rejectsAlreadyUsedToken() {
        MealToken token = mealToken(TokenStatus.USED, TODAY);
        when(mealTokenRepository.findByCode("abc")).thenReturn(Optional.of(token));

        ScanResult result = service.validate("abc", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.ALREADY_USED);
        verify(mealTokenRepository, never()).markUsed(any(), any(), any(), any(), any());
    }

    @Test
    void validate_rejectsRevokedToken() {
        MealToken token = mealToken(TokenStatus.REVOKED, TODAY);
        when(mealTokenRepository.findByCode("abc")).thenReturn(Optional.of(token));

        ScanResult result = service.validate("abc", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.REVOKED);
    }

    @Test
    void validate_rejectsExpiredToken() {
        MealToken token = mealToken(TokenStatus.EXPIRED, TODAY);
        when(mealTokenRepository.findByCode("abc")).thenReturn(Optional.of(token));

        ScanResult result = service.validate("abc", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.EXPIRED);
    }

    @Test
    void validate_rejectsTokenForAnotherDayWithoutConsumingIt() {
        MealToken token = mealToken(TokenStatus.ISSUED, TODAY.plusDays(1));
        when(mealTokenRepository.findByCode("abc")).thenReturn(Optional.of(token));

        ScanResult result = service.validate("abc", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.NOT_TODAY);
        verify(mealTokenRepository, never()).markUsed(any(), any(), any(), any(), any());
    }

    @Test
    void validate_rejectsWhenAnotherScanWonTheRace() {
        MealToken token = mealToken(TokenStatus.ISSUED, TODAY);
        when(mealTokenRepository.findByCode("abc")).thenReturn(Optional.of(token));
        stubMarkUsed(0);

        ScanResult result = service.validate("abc", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.ALREADY_USED);
    }

    @Test
    void validate_acceptsGuestToken() {
        Meal meal = mealOn(TODAY);
        GuestToken guest = mock(GuestToken.class);
        when(guest.getId()).thenReturn(2L);
        when(guest.getStatus()).thenReturn(TokenStatus.ISSUED);
        when(guest.getMeal()).thenReturn(meal);
        when(guest.getResidentId()).thenReturn(7L);
        when(guest.getGuestName()).thenReturn("Rahim");
        when(guestTokenRepository.findByCode("g1")).thenReturn(Optional.of(guest));
        when(guestTokenRepository.markUsed(eq(2L), eq(TokenStatus.ISSUED), eq(TokenStatus.USED),
                any(LocalDateTime.class), eq(STAFF_ID))).thenReturn(1);

        ScanResult result = service.validate("g1", STAFF_ID);

        assertThat(result.outcome()).isEqualTo(ScanOutcome.VALID);
        assertThat(result.tokenType()).isEqualTo("GUEST");
        assertThat(result.guestName()).isEqualTo("Rahim");
        assertThat(result.residentId()).isEqualTo(7L);
    }

    @Test
    void validate_rejectsBlankCode() {
        assertThatThrownBy(() -> service.validate("   ", STAFF_ID))
                .isInstanceOf(IllegalArgumentException.class);
    }
}