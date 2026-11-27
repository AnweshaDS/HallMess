package com.hallmess.meal.controller;

import com.hallmess.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MealSecurityIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern ID = Pattern.compile("\"id\":(\\d+)");
    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");
    // Each test uses its own meal date so the unique (date, type) rule never collides.
    private static final AtomicInteger DAY_OFFSET = new AtomicInteger(40);

    private static RequestPostProcessor asRole(String role) {
        return jwt().jwt(token -> token.subject("1")).authorities(new SimpleGrantedAuthority(role));
    }

    private static long idOf(String json) {
        Matcher matcher = ID.matcher(json);
        assertThat(matcher.find()).isTrue();
        return Long.parseLong(matcher.group(1));
    }

    private long createMenuItem() throws Exception {
        String body = mockMvc.perform(post("/api/menu-items").with(asRole("ROLE_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Item-%s","description":"Test item","category":"Main"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private long createMeal(LocalDate date, LocalDateTime cutoff) throws Exception {
        long menuItemId = createMenuItem();
        String body = mockMvc.perform(post("/api/meals").with(asRole("ROLE_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mealDate":"%s","type":"LUNCH","price":60.00,
                                 "cutoffTime":"%s","menuItemIds":[%d]}
                                """.formatted(date, cutoff, menuItemId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private String residentBearer() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "resident-" + suffix + "@test.local";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Test Resident","email":"%s","password":"Password123",
                                 "studentId":"S%s","roomNo":"A-101","hallName":"Hall One"}
                                """.formatted(email, suffix)))
                .andExpect(status().isCreated());
        String loginBody = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Password123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher matcher = TOKEN.matcher(loginBody);
        assertThat(matcher.find()).isTrue();
        return "Bearer " + matcher.group(1);
    }

    @Test
    void mealsEndpoint_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/meals")).andExpect(status().isUnauthorized());
    }

    @Test
    void resident_cannotCreateMenuItem_returns403() throws Exception {
        String body = mockMvc.perform(post("/api/menu-items").with(asRole("ROLE_RESIDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Forbidden","description":"x","category":"Main"}
                                """))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("\"status\":403", "\"message\"", "\"path\":\"/api/menu-items\"");
    }

    @Test
    void manager_createsMenuItem_andDuplicateNameIsConflict() throws Exception {
        String json = """
                {"name":"Unique-%s","description":"Steamed","category":"Staple"}
                """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/menu-items").with(asRole("ROLE_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/menu-items").with(asRole("ROLE_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isConflict());
    }

    @Test
    void manager_cannotOptIn_returns403() throws Exception {
        mockMvc.perform(put("/api/meals/1/selection").with(asRole("ROLE_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OPTED_IN\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void resident_optsIn_andReceivesAToken() throws Exception {
        LocalDate mealDate = LocalDate.now().plusDays(DAY_OFFSET.getAndIncrement());
        long mealId = createMeal(mealDate, LocalDateTime.now().plusDays(DAY_OFFSET.get() - 41));
        String bearer = residentBearer();

        String selection = mockMvc.perform(put("/api/meals/" + mealId + "/selection")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OPTED_IN\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(selection).contains("\"status\":\"OPTED_IN\"");

        String tokens = mockMvc.perform(get("/api/tokens/me").param("date", mealDate.toString())
                        .header("Authorization", bearer))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(tokens).isNotEqualTo("[]");
    }

    @Test
    void resident_optIn_afterCutoff_returnsConflict() throws Exception {
        LocalDate mealDate = LocalDate.now().plusDays(DAY_OFFSET.getAndIncrement());
        long mealId = createMeal(mealDate, LocalDateTime.now().minusHours(1));
        String bearer = residentBearer();

        String body = mockMvc.perform(put("/api/meals/" + mealId + "/selection")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OPTED_IN\"}"))
                .andExpect(status().isConflict())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("\"status\":409", "cutoff");
    }
}
