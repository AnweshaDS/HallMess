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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class AuthService {

    private static final String BAD_CREDENTIALS = "Invalid email or password";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ResidentRepository residentRepository;
    private final JwtBlacklistRepository blacklistRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final Clock clock;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       ResidentRepository residentRepository, JwtBlacklistRepository blacklistRepository,
                       PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService, Clock clock) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.residentRepository = residentRepository;
        this.blacklistRepository = blacklistRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.clock = clock;
    }

    /** Self-registration always creates a RESIDENT; MANAGER and STAFF accounts are created by an ADMIN. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String studentId = request.studentId().trim();

        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        if (residentRepository.existsByStudentId(studentId)) {
            throw new ConflictException("Student ID is already registered");
        }

        Role residentRole = roleRepository.findByName(RoleName.ROLE_RESIDENT)
                .orElseThrow(() -> new IllegalStateException("ROLE_RESIDENT is missing; the data seeder did not run"));

        User user = new User(request.fullName().trim(), email,
                passwordEncoder.encode(request.password()), LocalDateTime.now(clock));
        user.getRoles().add(residentRole);
        User saved = userRepository.save(user);

        residentRepository.save(new Resident(saved, studentId, request.roomNo().trim(), request.hallName().trim()));
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(() -> new UnauthorizedException(BAD_CREDENTIALS));

        // Same message for a wrong password, an unknown email and a disabled account.
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException(BAD_CREDENTIALS);
        }

        JwtTokenService.IssuedToken issued = jwtTokenService.issue(user);
        return new AuthResponse(issued.token(), "Bearer", issued.expiresInSeconds(), UserResponse.from(user));
    }

    /** Adds the token id to the blacklist; the JWT decoder rejects it from now on. Safe to call twice. */
    @Transactional
    public void logout(String jti, Instant expiresAt) {
        if (!blacklistRepository.existsById(jti)) {
            blacklistRepository.save(new JwtBlacklist(jti, expiresAt));
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
