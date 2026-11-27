package com.hallmess.user.controller;

import com.hallmess.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserAndBillingAdminApiIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");
    private static final Pattern ID = Pattern.compile("\"id\":(\\d+)");
    private static final Pattern LOGIN_USER_ID = Pattern.compile("\"user\":\\{\"id\":(\\d+)");

    @Value("${app.admin.email}")
    private String adminEmail;

    @Value("${app.admin.password}")
    private String adminPassword;

    private String json(String template, Object... args) {
        return template.formatted(args);
    }

    private MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder builder, String token, String body) {
        return builder.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String loginBody(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"email\":\"%s\",\"password\":\"%s\"}", email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String login(String email, String password) throws Exception {
        Matcher matcher = TOKEN.matcher(loginBody(email, password));
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private String registerResident(String suffix) throws Exception {
        String email = "resident-" + suffix + "@test.local";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"fullName\":\"Test Resident\",\"email\":\"%s\",\"password\":\"Password123\","
                                + "\"studentId\":\"S%s\",\"roomNo\":\"A-101\",\"hallName\":\"Hall One\"}", email, suffix)))
                .andExpect(status().isCreated());
        return login(email, "Password123");
    }

    private long idOf(MvcResult result) throws Exception {
        Matcher matcher = ID.matcher(result.getResponse().getContentAsString());
        assertThat(matcher.find()).isTrue();
        return Long.parseLong(matcher.group(1));
    }

    @Test
    void roleDenial_residentAndStaffGet403_anonymousGets401_onAdminAndResidentEndpoints() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = login(adminEmail, adminPassword);
        String residentToken = registerResident(suffix);

        // The admin creates a STAFF account and the staff member logs in.
        String staffEmail = "staff-" + suffix + "@test.local";
        mockMvc.perform(withBody(post("/api/admin/users"), adminToken,
                        json("{\"fullName\":\"Dining Staff\",\"email\":\"%s\",\"password\":\"Password123\","
                                + "\"roles\":[\"ROLE_STAFF\"]}", staffEmail)))
                .andExpect(status().isCreated());
        String staffToken = login(staffEmail, "Password123");

        // A resident cannot use admin endpoints: 403 in the shared error format.
        String denied = mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        assertThat(denied).contains("\"status\":403", "\"error\":\"Forbidden\"", "\"path\":\"/api/admin/users\"");
        mockMvc.perform(withBody(post("/api/admin/fixed-charges"), residentToken,
                        "{\"name\":\"Nope\",\"amount\":10.00,\"type\":\"MONTHLY_FLAT\"}"))
                .andExpect(status().isForbidden());

        // STAFF and ADMIN have no resident profile endpoint.
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/residents/me").header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/residents/me").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // No token at all: 401.
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/residents/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminManagesUsersAndFixedCharges_residentManagesOwnProfile() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminLogin = loginBody(adminEmail, adminPassword);
        Matcher tokenMatcher = TOKEN.matcher(adminLogin);
        assertThat(tokenMatcher.find()).isTrue();
        String adminToken = tokenMatcher.group(1);
        Matcher adminIdMatcher = LOGIN_USER_ID.matcher(adminLogin);
        assertThat(adminIdMatcher.find()).isTrue();
        long adminId = Long.parseLong(adminIdMatcher.group(1));

        // Create a MANAGER; a duplicate email is 409; ROLE_RESIDENT cannot be assigned (400).
        String managerEmail = "manager-" + suffix + "@test.local";
        String createBody = json("{\"fullName\":\"Hall Manager\",\"email\":\"%s\",\"password\":\"Password123\","
                + "\"roles\":[\"ROLE_MANAGER\"]}", managerEmail);
        MvcResult created = mockMvc.perform(withBody(post("/api/admin/users"), adminToken, createBody))
                .andExpect(status().isCreated()).andReturn();
        assertThat(created.getResponse().getContentAsString())
                .contains("ROLE_MANAGER").doesNotContain("passwordHash");
        long managerId = idOf(created);
        mockMvc.perform(withBody(post("/api/admin/users"), adminToken, createBody))
                .andExpect(status().isConflict());
        mockMvc.perform(withBody(post("/api/admin/users"), adminToken,
                        json("{\"fullName\":\"X\",\"email\":\"x-%s@test.local\",\"password\":\"Password123\","
                                + "\"roles\":[\"ROLE_RESIDENT\"]}", suffix)))
                .andExpect(status().isBadRequest());

        // Change roles, disable the account, then it can no longer log in.
        String rolesBody = mockMvc.perform(withBody(put("/api/admin/users/" + managerId + "/roles"), adminToken,
                        "{\"roles\":[\"ROLE_STAFF\"]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(rolesBody).contains("ROLE_STAFF").doesNotContain("ROLE_MANAGER");
        mockMvc.perform(withBody(put("/api/admin/users/" + managerId), adminToken,
                        json("{\"fullName\":\"Hall Manager\",\"email\":\"%s\",\"enabled\":false}", managerEmail)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("{\"email\":\"%s\",\"password\":\"Password123\"}", managerEmail)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/admin/users/" + managerId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/users/" + managerId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // Fixed charges: create, duplicate name, update, validation error, delete.
        String chargeName = "Hall fee " + suffix;
        MvcResult charge = mockMvc.perform(withBody(post("/api/admin/fixed-charges"), adminToken,
                        json("{\"name\":\"%s\",\"amount\":150.50,\"type\":\"MONTHLY_FLAT\"}", chargeName)))
                .andExpect(status().isCreated()).andReturn();
        assertThat(charge.getResponse().getContentAsString()).contains("\"active\":true", "150.5");
        long chargeId = idOf(charge);
        mockMvc.perform(withBody(post("/api/admin/fixed-charges"), adminToken,
                        json("{\"name\":\"%s\",\"amount\":1.00,\"type\":\"PER_DAY\"}", chargeName.toUpperCase())))
                .andExpect(status().isConflict());
        mockMvc.perform(withBody(put("/api/admin/fixed-charges/" + chargeId), adminToken,
                        json("{\"name\":\"%s\",\"amount\":12.00,\"type\":\"PER_DAY\",\"active\":false}", chargeName)))
                .andExpect(status().isOk());
        String invalid = mockMvc.perform(withBody(post("/api/admin/fixed-charges"), adminToken,
                        "{\"name\":\"\",\"amount\":-5,\"type\":\"PER_DAY\"}"))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertThat(invalid).contains("\"status\":400", "name", "amount");
        mockMvc.perform(delete("/api/admin/fixed-charges/" + chargeId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/fixed-charges/" + chargeId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // The admin cannot lock themselves out.
        mockMvc.perform(withBody(put("/api/admin/users/" + adminId + "/roles"), adminToken,
                        "{\"roles\":[\"ROLE_STAFF\"]}"))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/admin/users/" + adminId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // A resident reads and updates their own profile; the student id never changes.
        String residentToken = registerResident(suffix);
        String profile = mockMvc.perform(get("/api/residents/me").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(profile).contains("\"studentId\":\"S" + suffix + "\"", "\"roomNo\":\"A-101\"");
        String updated = mockMvc.perform(withBody(put("/api/residents/me"), residentToken,
                        "{\"fullName\":\"Renamed Resident\",\"roomNo\":\"B-202\",\"hallName\":\"Hall Two\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(updated).contains("\"fullName\":\"Renamed Resident\"", "\"roomNo\":\"B-202\"",
                "\"hallName\":\"Hall Two\"", "\"studentId\":\"S" + suffix + "\"");
    }
}
