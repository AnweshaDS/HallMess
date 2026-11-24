package com.hallmess.auth.controller;

import com.hallmess.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthFlowIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    private String registerJson(String email, String studentId) {
        return """
                {"fullName":"Test Resident","email":"%s","password":"Password123",
                 "studentId":"%s","roomNo":"A-101","hallName":"Hall One"}
                """.formatted(email, studentId);
    }

    private String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    @Test
    void registerLoginLogout_blacklistedTokenIsRejected_andErrorsUseApiErrorFormat() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "resident-" + suffix + "@test.local";

        // Protected endpoint without a token: 401 in the shared error format.
        String unauthenticated = mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        assertThat(unauthenticated).contains("\"status\":401", "\"error\":\"Unauthorized\"",
                "\"path\":\"/api/auth/logout\"", "\"timestamp\"", "\"message\"");

        // Register creates a RESIDENT; a second registration with the same email is a 409.
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, "S" + suffix)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, "T" + suffix)))
                .andExpect(status().isConflict());

        // Wrong password: 401. Correct password: a bearer token.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, "WrongPassword")))
                .andExpect(status().isUnauthorized());
        String loginBody = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, "Password123")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(loginBody).doesNotContain("passwordHash");
        Matcher matcher = TOKEN.matcher(loginBody);
        assertThat(matcher.find()).isTrue();
        String bearer = "Bearer " + matcher.group(1);

        // The token works once, then logout blacklists it.
        mockMvc.perform(post("/api/auth/logout").header("Authorization", bearer))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/logout").header("Authorization", bearer))
                .andExpect(status().isUnauthorized());
    }
}
