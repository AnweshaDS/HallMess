package com.hallmess.token;

import org.springframework.stereotype.Service;

/** Temporary placeholder so other modules can compile and run. Replaced by the real implementation. */
@Service
public class NoOpTokenService implements TokenService {

    @Override
    public Long issueToken(Long selectionId) {
        return null;
    }

    @Override
    public void revokeToken(Long selectionId) {
        // intentionally empty until the token module is implemented
    }

    @Override
    public long countUsedTokens(Long mealId) {
        return 0L;
    }
}
