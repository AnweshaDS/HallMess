package com.hallmess.token.controller;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealType;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.support.AbstractIntegrationTest;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.repository.MealTokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StaffTokenApiIntegrationTest extends AbstractIntegrationTest {

    private static final String VALIDATE_URL = "/api/staff/tokens/validate";

    @Autowired
    private MealRepository mealRepository;
    @Autowired
    private MealSelectionRepository selectionRepository;
    @Autowired
    private MealTokenRepository tokenRepository;
    @Autowired
    private Clock clock;

    private RequestPostProcessor asRole(String role) {
        return jwt().jwt(builder -> builder.subject("5"))
                .authorities(new SimpleGrantedAuthority(role));
    }

    private String json(String code) {
        return "{\"code\":\"" + code + "\"}";
    }

    /** Saves a meal for today (reused if it exists), a selection and an ISSUED token; returns its code. */
    private String saveIssuedTokenForToday() {
        LocalDate today = LocalDate.now(clock);
        MealType[] types = MealType.values();
        MealType type = types[types.length - 1];
        Meal meal = mealRepository.findByMealDateAndType(today, type)
                .orElseGet(() -> mealRepository.save(
                        new Meal(today, type, new BigDecimal("50.00"), LocalDateTime.now(clock).plusHours(2))));
        long residentId = ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000L);
        MealSelection selection = selectionRepository.save(
                new MealSelection(residentId, meal, SelectionStatus.OPTED_IN, LocalDateTime.now(clock)));
        String code = UUID.randomUUID().toString().replace("-", "");
        tokenRepository.save(new MealToken(selection, code, LocalDateTime.now(clock)));
        return code;
    }

    @Test
    void staffCanValidateATokenOnlyOnce() throws Exception {
        String code = saveIssuedTokenForToday();

        mockMvc.perform(post(VALIDATE_URL).with(asRole("ROLE_STAFF"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("VALID"));

        mockMvc.perform(post(VALIDATE_URL).with(asRole("ROLE_STAFF"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("ALREADY_USED"));
    }

    @Test
    void unknownCodeIsReportedAsNotFound() throws Exception {
        mockMvc.perform(post(VALIDATE_URL).with(asRole("ROLE_STAFF"))
                        .contentType(MediaType.APPLICATION_JSON).content(json("does-not-exist")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("NOT_FOUND"));
    }

    @Test
    void residentRoleCannotValidateTokens() throws Exception {
        String code = saveIssuedTokenForToday();

        mockMvc.perform(post(VALIDATE_URL).with(asRole("ROLE_RESIDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(code)))
                .andExpect(status().isForbidden());
    }

    @Test
    void validationRequiresAToken() throws Exception {
        mockMvc.perform(post(VALIDATE_URL)
                        .contentType(MediaType.APPLICATION_JSON).content(json("anything")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blankCodeIsRejectedWithBadRequest() throws Exception {
        mockMvc.perform(post(VALIDATE_URL).with(asRole("ROLE_STAFF"))
                        .contentType(MediaType.APPLICATION_JSON).content(json("   ")))
                .andExpect(status().isBadRequest());
    }
}