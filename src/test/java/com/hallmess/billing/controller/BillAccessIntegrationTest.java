package com.hallmess.billing.controller;

import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.support.AbstractIntegrationTest;
import com.hallmess.user.repository.ResidentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BillAccessIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");
    private static final Pattern ID = Pattern.compile("\"id\":(\\d+)");

    @Autowired
    private BillRepository billRepository;
    @Autowired
    private ResidentRepository residentRepository;

    @Value("${app.admin.email}")
    private String adminEmail;
    @Value("${app.admin.password}")
    private String adminPassword;

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher matcher = TOKEN.matcher(body);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private String registerResident(String tag) throws Exception {
        String email = "viewer-" + tag + "@test.local";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"fullName\":\"Viewer\",\"email\":\"%s\",\"password\":\"Password123\","
                                + "\"studentId\":\"V%s\",\"roomNo\":\"A-1\",\"hallName\":\"Hall One\"}").formatted(email, tag)))
                .andExpect(status().isCreated());
        return login(email, "Password123");
    }

    private String createAccount(String adminToken, String tag, String role) throws Exception {
        String email = role.toLowerCase() + "-" + tag + "@test.local";
        mockMvc.perform(post("/api/admin/users").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"fullName\":\"%s\",\"email\":\"%s\",\"password\":\"Password123\","
                                + "\"roles\":[\"ROLE_%s\"]}").formatted(role, email, role)))
                .andExpect(status().isCreated());
        return login(email, "Password123");
    }

    private long residentIdOf(String token) throws Exception {
        String body = mockMvc.perform(get("/api/residents/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Matcher matcher = ID.matcher(body);
        assertThat(matcher.find()).isTrue();
        return Long.parseLong(matcher.group(1));
    }

    private String read(long billId, String token) throws Exception {
        return mockMvc.perform(get("/api/bills/" + billId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void getBill_ownerManagerAndAdminCanRead_othersCannot_andPaidBillsStayProtectedWhenCached() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String adminToken = login(adminEmail, adminPassword);
        String ownerToken = registerResident("a" + tag.substring(1));
        String otherToken = registerResident("b" + tag.substring(1));
        String managerToken = createAccount(adminToken, tag, "MANAGER");
        String staffToken = createAccount(adminToken, tag, "STAFF");

        Bill bill = new Bill(residentRepository.findById(residentIdOf(ownerToken)).orElseThrow(),
                LocalDate.of(2025, 4, 1), LocalDateTime.of(2025, 5, 1, 2, 0));
        bill.addItem(BillItemType.FIXED_CHARGE, "Hall fee", 1, new BigDecimal("300.00"), new BigDecimal("300.00"));
        long billId = billRepository.save(bill).getId();

        // Unpaid: the owner, a manager and an admin can read it with its lines.
        assertThat(read(billId, ownerToken)).contains("\"id\":" + billId, "\"status\":\"GENERATED\"", "Hall fee");
        assertThat(read(billId, managerToken)).contains("\"id\":" + billId);
        assertThat(read(billId, adminToken)).contains("\"id\":" + billId);

        // Not allowed: another resident (403), dining staff (403), no token (401). Unknown bill: 404.
        mockMvc.perform(get("/api/bills/" + billId).header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/bills/" + billId).header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/bills/" + billId)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/bills/999999999").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/bills/999999999").header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isNotFound());

        // The bill is paid. The owner sees the new status at once (an unpaid bill is never served from cache).
        Bill paid = billRepository.findByResidentIdAndBillingMonth(
                residentIdOf(ownerToken), LocalDate.of(2025, 4, 1)).orElseThrow();
        paid.markPaid();
        billRepository.save(paid);
        assertThat(read(billId, ownerToken)).contains("\"status\":\"PAID\"");

        // Paid bills are cached now, and the ownership check still runs on every read.
        assertThat(read(billId, ownerToken)).contains("\"status\":\"PAID\"");
        assertThat(read(billId, managerToken)).contains("\"status\":\"PAID\"");
        mockMvc.perform(get("/api/bills/" + billId).header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }
}
