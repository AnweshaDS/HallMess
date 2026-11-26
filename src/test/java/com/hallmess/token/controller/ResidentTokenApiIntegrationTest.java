package com.hallmess.token.controller;

import com.hallmess.meal.entity.Meal;
import com.hallmess.meal.entity.MealType;
import com.hallmess.meal.repository.MealRepository;
import com.hallmess.selection.entity.MealSelection;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.support.AbstractIntegrationTest;
import com.hallmess.token.entity.MealToken;
import com.hallmess.token.repository.GuestTokenRepository;
import com.hallmess.token.repository.MealTokenRepository;
import com.hallmess.user.repository.ResidentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ResidentTokenApiIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern ACCESS_TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");
    private static final String PASSWORD = "Password123";

    @Autowired
    private MealRepository mealRepository;
    @Autowired
    private MealSelectionRepository selectionRepository;
    @Autowired
    private MealTokenRepository tokenRepository;
    @Autowired
    private GuestTokenRepository guestTokenRepository;
    @Autowired
    private ResidentRepository residentRepository;
    @Autowired
    private Clock clock;

    private record TestResident(String bearer, Long residentId) {
    }

    /** Registers a new resident through the real API, logs in, and returns the bearer header value. */
    private TestResident registerAndLogin() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "tok-" + suffix + "@test.local";
        String studentId = "TK" + suffix;

        String registerJson = """
                {"fullName":"Token Tester","email":"%s","password":"%s",
                 "studentId":"%s","roomNo":"B-202","hallName":"Hall One"}
                """.formatted(email, PASSWORD, studentId);
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registerJson))
                .andExpect(status().isCreated());

        String loginJson = """
                {"email":"%s","password":"%s"}
                """.formatted(email, PASSWORD);
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher matcher = ACCESS_TOKEN.matcher(body);
        assertThat(matcher.find()).isTrue();

        Long residentId = residentRepository.findAll().stream()
                .filter(r -> studentId.equals(r.getStudentId()))
                .findFirst().orElseThrow().getId();
        return new TestResident("Bearer " + matcher.group(1), residentId);
    }

    /** A random far-future date so these tests never collide with other meals in the shared database. */
    private LocalDate futureDate() {
        return LocalDate.now(clock).plusDays(ThreadLocalRandom.current().nextInt(30, 3000));
    }

    private Meal saveMeal(LocalDate date, LocalDateTime cutoff) {
        return mealRepository.save(new Meal(date, MealType.values()[0], new BigDecimal("55.00"), cutoff));
    }

    private Long saveIssuedToken(Long residentId, Meal meal) {
        MealSelection selection = selectionRepository.save(
                new MealSelection(residentId, meal, SelectionStatus.OPTED_IN, LocalDateTime.now(clock)));
        String code = UUID.randomUUID().toString().replace("-", "");
        return tokenRepository.save(new MealToken(selection, code, LocalDateTime.now(clock))).getId();
    }

    private void assertPng(byte[] png) {
        assertThat(png.length).isGreaterThan(8);
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(png[1]).isEqualTo((byte) 'P');
        assertThat(png[2]).isEqualTo((byte) 'N');
        assertThat(png[3]).isEqualTo((byte) 'G');
    }

    @Test
    void residentSeesOwnTokenAndItsQrCode() throws Exception {
        TestResident resident = registerAndLogin();
        LocalDate date = futureDate();
        Meal meal = saveMeal(date, LocalDateTime.now(clock).plusHours(2));
        Long tokenId = saveIssuedToken(resident.residentId(), meal);
        String code = tokenRepository.findById(tokenId).orElseThrow().getCode();

        mockMvc.perform(get("/api/tokens/me").param("date", date.toString())
                        .header("Authorization", resident.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value(code))
                .andExpect(jsonPath("$[0].status").value("ISSUED"));

        byte[] png = mockMvc.perform(get("/api/tokens/{id}/qr", tokenId)
                        .header("Authorization", resident.bearer()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        assertPng(png);
    }

    @Test
    void residentCannotOpenAnotherResidentsQrCode() throws Exception {
        TestResident resident = registerAndLogin();
        Meal meal = saveMeal(futureDate(), LocalDateTime.now(clock).plusHours(2));
        Long otherResidentId = ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000L);
        Long tokenId = saveIssuedToken(otherResidentId, meal);

        mockMvc.perform(get("/api/tokens/{id}/qr", tokenId)
                        .header("Authorization", resident.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void staffRoleCannotUseResidentTokenEndpoints() throws Exception {
        mockMvc.perform(get("/api/tokens/me")
                        .with(jwt().jwt(builder -> builder.subject("5"))
                                .authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void tokenEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/tokens/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void residentCanBuyAGuestTokenBeforeTheCutoffAndOpenItsQrCode() throws Exception {
        TestResident resident = registerAndLogin();
        Meal meal = saveMeal(futureDate(), LocalDateTime.now(clock).plusHours(2));
        String body = "{\"mealId\":%d,\"guestName\":\"Rahim\"}".formatted(meal.getId());

        mockMvc.perform(post("/api/guest-tokens").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", resident.bearer()).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.guestName").value("Rahim"))
                .andExpect(jsonPath("$.status").value("ISSUED"))
                .andExpect(jsonPath("$.code").isNotEmpty());

        mockMvc.perform(get("/api/guest-tokens/me").header("Authorization", resident.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].guestName").value("Rahim"));

        Long guestTokenId = guestTokenRepository
                .findByResidentIdOrderByCreatedAtDesc(resident.residentId()).get(0).getId();
        byte[] png = mockMvc.perform(get("/api/guest-tokens/{id}/qr", guestTokenId)
                        .header("Authorization", resident.bearer()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        assertPng(png);
    }

    @Test
    void guestTokenIsRejectedAfterTheCutoff() throws Exception {
        TestResident resident = registerAndLogin();
        Meal meal = saveMeal(futureDate(), LocalDateTime.now(clock).minusHours(1));
        String body = "{\"mealId\":%d,\"guestName\":\"Rahim\"}".formatted(meal.getId());

        mockMvc.perform(post("/api/guest-tokens").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", resident.bearer()).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void blankGuestNameIsRejectedWithBadRequest() throws Exception {
        TestResident resident = registerAndLogin();

        mockMvc.perform(post("/api/guest-tokens").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", resident.bearer())
                        .content("{\"mealId\":1,\"guestName\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }
}