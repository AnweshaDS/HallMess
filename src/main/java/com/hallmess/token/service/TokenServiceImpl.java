package com.hallmess.token.service;

import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.TokenService;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import com.hallmess.token.exception.InvalidSelectionStateException;
import com.hallmess.token.exception.SelectionNotFoundException;
import com.hallmess.token.factory.TokenFactory;
import com.hallmess.token.repository.MealTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@Transactional
public class TokenServiceImpl implements TokenService {

    private final MealSelectionRepository selectionRepository;
    private final MealTokenRepository tokenRepository;
    private final TokenFactory tokenFactory;
    private final Clock clock;

    public TokenServiceImpl(MealSelectionRepository selectionRepository,
                            MealTokenRepository tokenRepository,
                            TokenFactory tokenFactory,
                            Clock clock) {
        this.selectionRepository = selectionRepository;
        this.tokenRepository = tokenRepository;
        this.tokenFactory = tokenFactory;
        this.clock = clock;
    }

    @Override
    public Long issueToken(Long selectionId) {
        MealSelection selection = selectionRepository.findById(selectionId)
                .orElseThrow(() -> new SelectionNotFoundException(selectionId));
        if (selection.getStatus() != SelectionStatus.OPTED_IN) {
            throw new InvalidSelectionStateException(
                    "Cannot issue a token for a selection that is not opted in");
        }

        Optional<MealToken> existing = tokenRepository.findBySelectionId(selectionId);
        if (existing.isPresent()) {
            return reuseExisting(existing.get());
        }

        MealToken created = tokenFactory.createMealToken(selection);
        return tokenRepository.save(created).getId();
    }

    @Override
    public void revokeToken(Long selectionId) {
        tokenRepository.findBySelectionId(selectionId).ifPresent(token -> {
            if (token.getStatus() == TokenStatus.ISSUED) {
                token.setStatus(TokenStatus.REVOKED);
                tokenRepository.save(token);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public long countUsedTokens(Long mealId) {
        return tokenRepository.countByMealIdAndStatus(mealId, TokenStatus.USED);
    }

    /**
     * There is one token row per selection. A resident who opts out and back in gets the
     * same row back with a fresh code, so the old QR code can never be used again.
     */
    private Long reuseExisting(MealToken token) {
        if (token.getStatus() == TokenStatus.REVOKED) {
            token.setCode(tokenFactory.newCode());
            token.setStatus(TokenStatus.ISSUED);
            token.setIssuedAt(LocalDateTime.now(clock));
            token.setUsedAt(null);
            token.setScannedByUserId(null);
            return tokenRepository.save(token).getId();
        }
        if (token.getStatus() == TokenStatus.EXPIRED) {
            throw new InvalidSelectionStateException("The token for this selection has expired");
        }
        // ISSUED or USED: nothing to change
        return token.getId();
    }
}
