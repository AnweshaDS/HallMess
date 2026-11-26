package com.hallmess.auth.dto;

import com.hallmess.user.dto.UserResponse;

public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
