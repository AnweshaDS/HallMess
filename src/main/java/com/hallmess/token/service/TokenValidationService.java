package com.hallmess.token.service;

import com.hallmess.meal.entity.Meal;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.token.dto.ScanOutcome;
import com.hallmess.token.dto.ScanResult;
import com.hallmess.token.entity.GuestToken;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import com.hallmess.token.repository.GuestTokenRepository;
import com.hallmess.token.repository.MealTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Validates a scanned QR code. The final step is an atomic conditional update
 * (status ISSUED to USED), so two simultaneous scans of the same code can never both succeed.
 */
@Service
@Transactional
public class TokenValidationService {

    private final MealTokenRepository mealTokenRepository;
    private final GuestTokenRepository guestTokenRepository;
    private final Clock clock;

    public TokenValidationService(MealTokenRepository mealTokenRepository,
                                  GuestTokenRepository guestTokenRepository,
                                  Clock clock) {
        this.mealTokenRepository = mealTokenRepository;
        this.guestTokenRepository = guestTokenRepository;
        this.clock = clock;
    }

    public ScanResult validate(String code, Long staffUserId) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code is required");
        }
        String trimmed = code.trim();

        Optional<MealToken> mealToken = mealTokenRepository.findByCode(trimmed);
        if (mealToken.isPresent()) {
            return validateMealToken(mealToken.get(), staffUserId);
        }
        Optional<GuestToken> guestToken = guestTokenRepository.findByCode(trimmed);
        if (guestToken.isPresent()) {
            return validateGuestToken(guestToken.get(), staffUserId);
        }
        return ScanResult.rejected(ScanOutcome.NOT_FOUND, "Unknown token");
    }

    private ScanResult validateMealToken(MealToken token, Long staffUserId) {
        MealSelection selection = token.getSelection();
        Meal meal = selection.getMeal();

        Optional<ScanOutcome> rejection = rejectionFor(token.getStatus(), meal.getMealDate());
        if (rejection.isPresent()) {
            return ScanResult.rejected(rejection.get(), messageFor(rejection.get()));
        }

        int changed = mealTokenRepository.markUsed(token.getId(), TokenStatus.ISSUED,
                TokenStatus.USED, LocalDateTime.now(clock), staffUserId);
        if (changed == 0) {
            return ScanResult.rejected(ScanOutcome.ALREADY_USED, messageFor(ScanOutcome.ALREADY_USED));
        }
        return ScanResult.accepted("MEAL", selection.getResidentId(), null,
                meal.getMealDate(), meal.getType());
    }

    private ScanResult validateGuestToken(GuestToken token, Long staffUserId) {
        Meal meal = token.getMeal();

        Optional<ScanOutcome> rejection = rejectionFor(token.getStatus(), meal.getMealDate());
        if (rejection.isPresent()) {
            return ScanResult.rejected(rejection.get(), messageFor(rejection.get()));
        }

        int changed = guestTokenRepository.markUsed(token.getId(), TokenStatus.ISSUED,
                TokenStatus.USED, LocalDateTime.now(clock), staffUserId);
        if (changed == 0) {
            return ScanResult.rejected(ScanOutcome.ALREADY_USED, messageFor(ScanOutcome.ALREADY_USED));
        }
        return ScanResult.accepted("GUEST", token.getResidentId(), token.getGuestName(),
                meal.getMealDate(), meal.getType());
    }

    private Optional<ScanOutcome> rejectionFor(TokenStatus status, LocalDate mealDate) {
        switch (status) {
            case USED:
                return Optional.of(ScanOutcome.ALREADY_USED);
            case REVOKED:
                return Optional.of(ScanOutcome.REVOKED);
            case EXPIRED:
                return Optional.of(ScanOutcome.EXPIRED);
            default:
                break;
        }
        if (!mealDate.equals(LocalDate.now(clock))) {
            return Optional.of(ScanOutcome.NOT_TODAY);
        }
        return Optional.empty();
    }

    private String messageFor(ScanOutcome outcome) {
        return switch (outcome) {
            case ALREADY_USED -> "This token was already used";
            case REVOKED -> "This token was cancelled by the resident";
            case EXPIRED -> "This token has expired";
            case NOT_TODAY -> "This token is for a different day";
            case NOT_FOUND -> "Unknown token";
            case VALID -> "Token accepted";
        };
    }
}