package com.hallmess.user.service;

import com.hallmess.common.exception.BadRequestException;
import com.hallmess.common.exception.ConflictException;
import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.user.dto.CreateUserRequest;
import com.hallmess.user.dto.UpdateRolesRequest;
import com.hallmess.user.dto.UpdateUserRequest;
import com.hallmess.user.dto.UserResponse;
import com.hallmess.user.entity.Role;
import com.hallmess.user.entity.RoleName;
import com.hallmess.user.entity.User;
import com.hallmess.user.repository.ResidentRepository;
import com.hallmess.user.repository.RoleRepository;
import com.hallmess.user.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Admin-side user management. Residents are created only by self-registration. */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ResidentRepository residentRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository userRepository, RoleRepository roleRepository,
                       ResidentRepository residentRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.residentRepository = residentRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return userRepository.findAll(Sort.by("id")).stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(find(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        rejectResidentRole(request.roles());
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }

        User user = new User(request.fullName().trim(), email,
                passwordEncoder.encode(request.password()), LocalDateTime.now(clock));
        user.setRoles(loadRoles(request.roles()));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, Long callerId) {
        User user = find(id);

        String email = normalizeEmail(request.email());
        if (!email.equals(user.getEmail()) && userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        if (Boolean.FALSE.equals(request.enabled()) && id.equals(callerId)) {
            throw new ConflictException("You cannot disable your own account");
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        if (request.enabled() != null) {
            user.setEnabled(request.enabled());
        }
        return UserResponse.from(user);
    }

    /**
     * Replaces the MANAGER, STAFF and ADMIN roles of a user. ROLE_RESIDENT is never granted or removed here:
     * it belongs to users who self-registered (they have a Resident profile) and is kept as it is.
     */
    @Transactional
    public UserResponse updateRoles(Long id, UpdateRolesRequest request, Long callerId) {
        User user = find(id);
        rejectResidentRole(request.roles());
        if (id.equals(callerId) && !request.roles().contains(RoleName.ROLE_ADMIN)) {
            throw new ConflictException("You cannot remove your own ADMIN role");
        }

        Set<RoleName> target = EnumSet.noneOf(RoleName.class);
        target.addAll(request.roles());
        if (residentRepository.findByUserId(id).isPresent()) {
            target.add(RoleName.ROLE_RESIDENT);
        }
        if (target.isEmpty()) {
            throw new BadRequestException("A user needs at least one role");
        }

        user.setRoles(loadRoles(target));
        return UserResponse.from(user);
    }

    @Transactional
    public void delete(Long id, Long callerId) {
        User user = find(id);
        if (id.equals(callerId)) {
            throw new ConflictException("You cannot delete your own account");
        }
        if (residentRepository.findByUserId(id).isPresent()) {
            throw new ConflictException("A resident account has meals and bills attached; disable it instead");
        }
        userRepository.delete(user);
    }

    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User " + id + " not found"));
    }

    private void rejectResidentRole(Set<RoleName> roles) {
        if (roles.contains(RoleName.ROLE_RESIDENT)) {
            throw new BadRequestException("ROLE_RESIDENT cannot be assigned here; residents register themselves");
        }
    }

    private Set<Role> loadRoles(Set<RoleName> names) {
        Set<Role> roles = new HashSet<>();
        for (RoleName name : names) {
            roles.add(roleRepository.findByName(name)
                    .orElseThrow(() -> new IllegalStateException("Role " + name + " is missing from the database")));
        }
        return roles;
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
