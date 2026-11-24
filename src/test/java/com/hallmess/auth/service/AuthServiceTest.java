package com.hallmess.auth.service;

import com.hallmess.auth.dto.AuthResponse;
import com.hallmess.auth.dto.LoginRequest;
import com.hallmess.auth.dto.RegisterRequest;
import com.hallmess.auth.entity.JwtBlacklist;
import com.hallmess.auth.repository.JwtBlacklistRepository;
import com.hallmess.common.exception.ConflictException;
import com.hallmess.common.exception.UnauthorizedException;
import com.hallmess.user.dto.UserResponse;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.entity.Role;
import com.hallmess.user.entity.RoleName;
import com.hallmess.user.entity.User;
import com.hallmess.user.repository.ResidentRepository;
import com.hallmess.user.repository.RoleRepository;
import com.hallmess.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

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

class AuthServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-22T04:00:00Z"), ZoneId.of("Asia/Dhaka"));

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private ResidentRepository residentRepository;
    private JwtBlacklistRepository blacklistRepository;
    private PasswordEncoder passwordEncoder;
    private JwtTokenService jwtTokenService;
    private AuthService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        residentRepository = mock(ResidentRepository.class);
        blacklistRepository = mock(JwtBlacklistRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtTokenService = mock(JwtTokenService.class);
        service = new AuthService(userRepository, roleRepository, residentRepository,
                blacklistRepository, passwordEncoder, jwtTokenService, FIXED_CLOCK);
    }

    private RegisterRequest registerRequest() {
        return new RegisterRequest("  Rahim Uddin ", " Rahim@Example.com ", "password123",
                "2107001", "B-204", "Hall One");
    }

    private User userWithRole() {
        User user = new User("Rahim Uddin", "rahim@example.com", "stored-hash",
                LocalDateTime.of(2026, 11, 22, 10, 0));
        user.getRoles().add(new Role(RoleName.ROLE_RESIDENT));
        return user;
    }

    @Test
    void register_createsEnabledUserWithResidentRoleAndResidentProfile() {
        when(userRepository.existsByEmail("rahim@example.com")).thenReturn(false);
        when(residentRepository.existsByStudentId("2107001")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_RESIDENT))
                .thenReturn(Optional.of(new Role(RoleName.ROLE_RESIDENT)));
        when(passwordEncoder.encode("password123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = service.register(registerRequest());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertThat(saved.getEmail()).isEqualTo("rahim@example.com");
        assertThat(saved.getFullName()).isEqualTo("Rahim Uddin");
        assertThat(saved.getPasswordHash()).isEqualTo("encoded");
        assertThat(saved.isEnabled()).isTrue();
        assertThat(saved.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 11, 22, 10, 0));
        assertThat(response.roles()).containsExactly("ROLE_RESIDENT");

        ArgumentCaptor<Resident> residentCaptor = ArgumentCaptor.forClass(Resident.class);
        verify(residentRepository).save(residentCaptor.capture());
        assertThat(residentCaptor.getValue().getStudentId()).isEqualTo("2107001");
        assertThat(residentCaptor.getValue().getRoomNo()).isEqualTo("B-204");
    }

    @Test
    void register_duplicateEmail_throwsConflictAndSavesNothing() {
        when(userRepository.existsByEmail("rahim@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(registerRequest()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Email");

        verify(userRepository, never()).save(any(User.class));
        verify(residentRepository, never()).save(any(Resident.class));
    }

    @Test
    void login_validCredentials_returnsBearerToken() {
        User user = userWithRole();
        when(userRepository.findByEmail("rahim@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "stored-hash")).thenReturn(true);
        when(jwtTokenService.issue(user)).thenReturn(
                new JwtTokenService.IssuedToken("signed.jwt.value", Instant.parse("2026-11-22T05:00:00Z"), 3600));

        AuthResponse response = service.login(new LoginRequest(" Rahim@Example.com ", "password123"));

        assertThat(response.accessToken()).isEqualTo("signed.jwt.value");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(3600);
        assertThat(response.user().email()).isEqualTo("rahim@example.com");
    }

    @Test
    void login_wrongPassword_throwsUnauthorizedWithoutIssuingToken() {
        User user = userWithRole();
        when(userRepository.findByEmail("rahim@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "stored-hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("rahim@example.com", "wrong-password")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid email or password");

        verify(jwtTokenService, never()).issue(any(User.class));
    }

    @Test
    void logout_addsTokenIdToBlacklistOnlyOnce() {
        Instant expiry = Instant.parse("2026-11-22T05:00:00Z");
        when(blacklistRepository.existsById("jti-1")).thenReturn(false, true);

        service.logout("jti-1", expiry);
        service.logout("jti-1", expiry);

        ArgumentCaptor<JwtBlacklist> captor = ArgumentCaptor.forClass(JwtBlacklist.class);
        verify(blacklistRepository).save(captor.capture());
        assertThat(captor.getValue().getJti()).isEqualTo("jti-1");
        assertThat(captor.getValue().getExpiresAt()).isEqualTo(expiry);
    }
}
