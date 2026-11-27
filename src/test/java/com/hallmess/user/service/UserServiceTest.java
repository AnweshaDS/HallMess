package com.hallmess.user.service;

import com.hallmess.common.exception.BadRequestException;
import com.hallmess.common.exception.ConflictException;
import com.hallmess.user.dto.CreateUserRequest;
import com.hallmess.user.dto.UpdateRolesRequest;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-22T04:00:00Z"), ZoneId.of("Asia/Dhaka"));

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private ResidentRepository residentRepository;
    private UserService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        residentRepository = mock(ResidentRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        service = new UserService(userRepository, roleRepository, residentRepository, passwordEncoder, FIXED_CLOCK);
    }

    private User userWithId(long id, RoleName... roles) {
        User user = new User("Test User", "user" + id + "@test.local", "hash", LocalDateTime.of(2026, 11, 22, 10, 0));
        ReflectionTestUtils.setField(user, "id", id);
        for (RoleName role : roles) {
            user.getRoles().add(new Role(role));
        }
        return user;
    }

    private void stubRoleLookup() {
        for (RoleName name : RoleName.values()) {
            when(roleRepository.findByName(name)).thenReturn(Optional.of(new Role(name)));
        }
    }

    @Test
    void create_withResidentRole_isRejectedAndNothingIsSaved() {
        CreateUserRequest request = new CreateUserRequest("New Staff", "staff@test.local", "password123",
                Set.of(RoleName.ROLE_RESIDENT));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ROLE_RESIDENT");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void updateRoles_removingOwnAdminRole_isRejected() {
        User admin = userWithId(1L, RoleName.ROLE_ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.updateRoles(1L, new UpdateRolesRequest(Set.of(RoleName.ROLE_MANAGER)), 1L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("own ADMIN role");

        assertThat(admin.getRoles()).extracting(Role::getName).containsExactly(RoleName.ROLE_ADMIN);
    }

    @Test
    void updateRoles_keepsResidentRoleForSelfRegisteredUser() {
        User resident = userWithId(7L, RoleName.ROLE_RESIDENT);
        when(userRepository.findById(7L)).thenReturn(Optional.of(resident));
        when(residentRepository.findByUserId(7L))
                .thenReturn(Optional.of(new Resident(resident, "2107001", "A-1", "Hall One")));
        stubRoleLookup();

        UserResponse response = service.updateRoles(7L, new UpdateRolesRequest(Set.of(RoleName.ROLE_MANAGER)), 1L);

        assertThat(response.roles()).containsExactly("ROLE_MANAGER", "ROLE_RESIDENT");
    }
}
