package com.hallmess.token.service;

import com.hallmess.token.TokenUsageService;
import com.hallmess.token.dto.UsedGuestMealView;
import com.hallmess.token.dto.UsedMealView;
import com.hallmess.token.entity.TokenStatus;
import com.hallmess.token.repository.GuestTokenRepository;
import com.hallmess.token.repository.MealTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TokenUsageServiceImpl implements TokenUsageService {

    private final MealTokenRepository mealTokenRepository;
    private final GuestTokenRepository guestTokenRepository;

    public TokenUsageServiceImpl(MealTokenRepository mealTokenRepository,
                                 GuestTokenRepository guestTokenRepository) {
        this.mealTokenRepository = mealTokenRepository;
        this.guestTokenRepository = guestTokenRepository;
    }

    @Override
    public List<UsedMealView> findUsedMeals(Long residentId, LocalDate from, LocalDate to) {
        checkArguments(residentId, from, to);
        return mealTokenRepository.findUsedMeals(residentId, TokenStatus.USED, from, to);
    }

    @Override
    public List<UsedGuestMealView> findUsedGuestMeals(Long residentId, LocalDate from, LocalDate to) {
        checkArguments(residentId, from, to);
        return guestTokenRepository.findUsedGuestMeals(residentId, TokenStatus.USED, from, to);
    }

    private void checkArguments(Long residentId, LocalDate from, LocalDate to) {
        if (residentId == null || from == null || to == null) {
            throw new IllegalArgumentException("residentId, from and to are required");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
    }
}
