package com.hallmess.token.service;

import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.entity.TokenStatus;
import com.hallmess.token.exception.InvalidSelectionStateException;
import com.hallmess.token.exception.SelectionNotFoundException;
import com.hallmess.token.factory.TokenFactory;
import com.hallmess.token.repository.MealTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TokenServiceImplTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-22T04:00:00Z"), ZoneId.of("Asia/Dhaka"));

    private MealSelectionRepository selectionRepository;
    private MealTokenRepository tokenRepository;
    private TokenFactory tokenFactory;
    private TokenServiceImpl service;

    @BeforeEach
    void setUp() {
        selectionRepository = mock(MealSelectionRepository.class);
        tokenRepository = mock(MealTokenRepository.class);
        tokenFactory = mock(TokenFactory.class);
        service = new TokenServiceImpl(selectionRepository, tokenRepository, tokenFactory, FIXED_CLOCK);
    }

    private MealSelection selectionWithStatus(SelectionStatus status) {
        MealSelection selection = mock(MealSelection.class);
        when(selection.getStatus()).thenReturn(status);
        return selection;
    }

    @Test
    void issueToken_createsTokenForOptedInSelection() {
        MealSelection selection = selectionWithStatus(SelectionStatus.OPTED_IN);
        MealToken created = mock(MealToken.class);
        when(created.getId()).thenReturn(5L);
        when(selectionRepository.findById(1L)).thenReturn(Optional.of(selection));
        when(tokenRepository.findBySelectionId(1L)).thenReturn(Optional.empty());
        when(tokenFactory.createMealToken(selection)).thenReturn(created);
        when(tokenRepository.save(created)).thenReturn(created);

        Long id = service.issueToken(1L);

        assertThat(id).isEqualTo(5L);
        verify(tokenRepository).save(created);
    }

    @Test
    void issueToken_failsWhenSelectionDoesNotExist() {
        when(selectionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.issueToken(99L))
                .isInstanceOf(SelectionNotFoundException.class);
    }

    @Test
    void issueToken_failsWhenSelectionIsOptedOut() {
        MealSelection selection = selectionWithStatus(SelectionStatus.OPTED_OUT);
        when(selectionRepository.findById(1L)).thenReturn(Optional.of(selection));

        assertThatThrownBy(() -> service.issueToken(1L))
                .isInstanceOf(InvalidSelectionStateException.class);
        verify(tokenRepository, never()).save(any(MealToken.class));
    }

    @Test
    void issueToken_reissuesRevokedTokenWithNewCode() {
        MealSelection selection = selectionWithStatus(SelectionStatus.OPTED_IN);
        MealToken revoked = new MealToken(selection, "oldcode", LocalDateTime.of(2026, 11, 20, 9, 0));
        revoked.setStatus(TokenStatus.REVOKED);
        when(selectionRepository.findById(1L)).thenReturn(Optional.of(selection));
        when(tokenRepository.findBySelectionId(1L)).thenReturn(Optional.of(revoked));
        when(tokenFactory.newCode()).thenReturn("newcode");
        when(tokenRepository.save(any(MealToken.class))).thenAnswer(inv -> inv.getArgument(0));

        service.issueToken(1L);

        assertThat(revoked.getStatus()).isEqualTo(TokenStatus.ISSUED);
        assertThat(revoked.getCode()).isEqualTo("newcode");
        assertThat(revoked.getIssuedAt()).isEqualTo(LocalDateTime.of(2026, 11, 22, 10, 0));
        verify(tokenFactory, never()).createMealToken(any(MealSelection.class));
    }

    @Test
    void issueToken_keepsExistingIssuedTokenUnchanged() {
        MealSelection selection = selectionWithStatus(SelectionStatus.OPTED_IN);
        MealToken issued = mock(MealToken.class);
        when(issued.getStatus()).thenReturn(TokenStatus.ISSUED);
        when(issued.getId()).thenReturn(9L);
        when(selectionRepository.findById(1L)).thenReturn(Optional.of(selection));
        when(tokenRepository.findBySelectionId(1L)).thenReturn(Optional.of(issued));

        Long id = service.issueToken(1L);

        assertThat(id).isEqualTo(9L);
        verify(issued, never()).setCode(any(String.class));
        verify(tokenRepository, never()).save(any(MealToken.class));
    }

    @Test
    void revokeToken_marksIssuedTokenAsRevoked() {
        MealSelection selection = mock(MealSelection.class);
        MealToken token = new MealToken(selection, "code", LocalDateTime.of(2026, 11, 22, 8, 0));
        when(tokenRepository.findBySelectionId(1L)).thenReturn(Optional.of(token));

        service.revokeToken(1L);

        assertThat(token.getStatus()).isEqualTo(TokenStatus.REVOKED);
        verify(tokenRepository).save(token);
    }

    @Test
    void revokeToken_leavesUsedTokenAlone() {
        MealSelection selection = mock(MealSelection.class);
        MealToken token = new MealToken(selection, "code", LocalDateTime.of(2026, 11, 22, 8, 0));
        token.setStatus(TokenStatus.USED);
        when(tokenRepository.findBySelectionId(1L)).thenReturn(Optional.of(token));

        service.revokeToken(1L);

        assertThat(token.getStatus()).isEqualTo(TokenStatus.USED);
        verify(tokenRepository, never()).save(any(MealToken.class));
    }

    @Test
    void countUsedTokens_countsOnlyUsedStatusForTheMeal() {
        when(tokenRepository.countByMealIdAndStatus(3L, TokenStatus.USED)).thenReturn(42L);

        assertThat(service.countUsedTokens(3L)).isEqualTo(42L);
    }
}