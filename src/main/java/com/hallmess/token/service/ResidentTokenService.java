package com.hallmess.token.service;

import com.hallmess.common.exception.ConflictException;
import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealStatus;
import com.hallmess.meal.repository.MealRepository;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Everything a resident can do with tokens: list, show QR, buy guest tokens. */
@Service
@Transactional(readOnly = true)
public class ResidentTokenService {

    private static final int QR_SIZE_PIXELS = 300;

    private final ResidentRepository residentRepository;
    private final MealTokenRepository mealTokenRepository;
    private final GuestTokenRepository guestTokenRepository;
    private final MealRepository mealRepository;
    private final TokenFactory tokenFactory;
    private final QrGenerator qrGenerator;
    private final Clock clock;

    public ResidentTokenService(ResidentRepository residentRepository,
                                MealTokenRepository mealTokenRepository,
                                GuestTokenRepository guestTokenRepository,
                                MealRepository mealRepository,
                                TokenFactory tokenFactory,
                                QrGenerator qrGenerator,
                                Clock clock) {
        this.residentRepository = residentRepository;
        this.mealTokenRepository = mealTokenRepository;
        this.guestTokenRepository = guestTokenRepository;
        this.mealRepository = mealRepository;
        this.tokenFactory = tokenFactory;
        this.qrGenerator = qrGenerator;
        this.clock = clock;
    }

    public List<TokenResponse> findMyTokens(Long userId, LocalDate date) {
        Long residentId = residentIdFor(userId);
        LocalDate day = date != null ? date : LocalDate.now(clock);
        return mealTokenRepository.findByResidentIdAndMealDate(residentId, day).stream()
                .map(this::toResponse)
                .toList();
    }

    public byte[] mealTokenQr(Long userId, Long tokenId) {
        Long residentId = residentIdFor(userId);
        MealToken token = mealTokenRepository.findById(tokenId)
                .filter(t -> residentId.equals(t.getSelection().getResidentId()))
                .orElseThrow(() -> new ResourceNotFoundException("Token not found"));
        if (token.getStatus() != TokenStatus.ISSUED) {
            throw new ConflictException("This token is no longer active");
        }
        return qrGenerator.generatePng(token.getCode(), QR_SIZE_PIXELS);
    }

    @Transactional
    public GuestTokenResponse createGuestToken(Long userId, GuestTokenRequest request) {
        Long residentId = residentIdFor(userId);
        Meal meal = mealRepository.findById(request.mealId())
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found: " + request.mealId()));
        boolean beforeCutoff = LocalDateTime.now(clock).isBefore(meal.getCutoffTime());
        if (meal.getStatus() != MealStatus.OPEN || !beforeCutoff) {
            throw new ConflictException("Guest tokens can only be bought before the cutoff time");
        }
        GuestToken created = tokenFactory.createGuestToken(residentId, meal, request.guestName());
        return toGuestResponse(guestTokenRepository.save(created));
    }

    public List<GuestTokenResponse> findMyGuestTokens(Long userId) {
        Long residentId = residentIdFor(userId);
        return guestTokenRepository.findByResidentIdOrderByCreatedAtDesc(residentId).stream()
                .map(this::toGuestResponse)
                .toList();
    }

    public byte[] guestTokenQr(Long userId, Long tokenId) {
        Long residentId = residentIdFor(userId);
        GuestToken token = guestTokenRepository.findById(tokenId)
                .filter(t -> residentId.equals(t.getResidentId()))
                .orElseThrow(() -> new ResourceNotFoundException("Guest token not found"));
        if (token.getStatus() != TokenStatus.ISSUED) {
            throw new ConflictException("This token is no longer active");
        }
        return qrGenerator.generatePng(token.getCode(), QR_SIZE_PIXELS);
    }

    private Long residentIdFor(Long userId) {
        return residentRepository.findByUserId(userId)
                .map(Resident::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Resident profile not found for this account"));
    }

    private TokenResponse toResponse(MealToken token) {
        Meal meal = token.getSelection().getMeal();
        return new TokenResponse(token.getId(), token.getCode(), token.getStatus(),
                meal.getMealDate(), meal.getType(), token.getIssuedAt());
    }

    private GuestTokenResponse toGuestResponse(GuestToken token) {
        Meal meal = token.getMeal();
        return new GuestTokenResponse(token.getId(), token.getCode(), token.getGuestName(),
                token.getStatus(), token.getPrice(), meal.getMealDate(), meal.getType());
    }
}