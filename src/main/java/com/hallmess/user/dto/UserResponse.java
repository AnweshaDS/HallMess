package com.hallmess.user.dto;

import com.hallmess.user.entity.Role;
import com.hallmess.user.entity.User;

import java.util.List;

/** What the API returns about a user. Never includes the password hash. */
public record UserResponse(Long id, String fullName, String email, boolean enabled, List<String> roles) {

    public static UserResponse from(User user) {
        List<String> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .map(Enum::name)
                .sorted()
                .toList();
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.isEnabled(), roleNames);
    }
}
