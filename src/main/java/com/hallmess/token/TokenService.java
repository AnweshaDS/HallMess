package com.hallmess.token;

public interface TokenService {

    /** Issues a meal token for an opted-in selection and returns the token id. */
    Long issueToken(Long selectionId);

    /** Revokes the token for a selection that was opted out before the cutoff. */
    void revokeToken(Long selectionId);

    /**
     * Number of resident meal tokens for this meal that staff have scanned (status USED).
     * Guest tokens are not included, so this can be compared with the opted-in count.
     */
    long countUsedTokens(Long mealId);
}
