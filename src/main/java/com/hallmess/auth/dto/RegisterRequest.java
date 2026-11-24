package com.hallmess.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Email @Size(max = 150) String email,
        // BCrypt only uses the first 72 bytes, so longer passwords are rejected instead of silently cut.
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 30) String studentId,
        @NotBlank @Size(max = 20) String roomNo,
        @NotBlank @Size(max = 100) String hallName) {
}
