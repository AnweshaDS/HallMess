package com.hallmess.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Bound from ADMIN_EMAIL and ADMIN_PASSWORD; used only to seed the first ADMIN account. */
@Validated
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(
        @NotBlank String email,
        @NotBlank @Size(min = 8, message = "ADMIN_PASSWORD must be at least 8 characters") String password) {
}
