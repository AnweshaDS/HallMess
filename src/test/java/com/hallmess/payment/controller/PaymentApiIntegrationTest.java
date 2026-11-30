package com.hallmess.payment.controller;

import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.entity.BillStatus;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.payment.entity.Payment;
import com.hallmess.payment.entity.PaymentStatus;
import com.hallmess.payment.repository.PaymentRepository;
import com.hallmess.support.AbstractIntegrationTest;
import com.hallmess.user.repository.ResidentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentApiIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");
    private static final Pattern ID = Pattern.compile("\"id\":(\\d+)");

    @Autowired
    private BillRepository billRepository;
    @Autowired
    private PaymentRepository paymentRepository;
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

    private String registerResident(String suffix) throws Exception {
        String email = "payer-" + suffix + "@test.local";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"fullName\":\"Payer\",\"email\":\"%s\",\"password\":\"Password123\","
                                + "\"studentId\":\"P%s\",\"roomNo\":\"A-1\",\"hallName\":\"Hall One\"}").formatted(email, suffix)))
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

    private MockHttpServletRequestBuilder pay(long billId, String token, String json) {
        return post("/api/bills/" + billId + "/payments").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    void payBill_declineIsRecorded_successMarksPaid_secondPaymentConflicts_andRolesAreEnforced() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String ownerToken = registerResident(suffix);
        String otherToken = registerResident("o" + suffix.substring(1));
        String adminToken = login(adminEmail, adminPassword);

        // A bill of 300.00 for the owner (created directly; billing has its own test).
        Bill bill = new Bill(residentRepository.findById(residentIdOf(ownerToken)).orElseThrow(),
                LocalDate.of(2025, 3, 1), LocalDateTime.of(2025, 4, 1, 2, 0));
        bill.addItem(BillItemType.FIXED_CHARGE, "Hall fee", 1, new BigDecimal("300.00"), new BigDecimal("300.00"));
        long billId = billRepository.save(bill).getId();

        String good = "{\"method\":\"MOBILE_BANKING\",\"account\":\"01712345678\"}";
        String declined = "{\"method\":\"CARD\",\"account\":\"DECLINE-demo\"}";

        // Not allowed: another resident (403), an admin (403), no token (401), an unknown bill (404), bad body (400).
        mockMvc.perform(pay(billId, otherToken, good)).andExpect(status().isForbidden());
        mockMvc.perform(pay(billId, adminToken, good)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/bills/" + billId + "/payments").contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(pay(999_999_999L, ownerToken, good)).andExpect(status().isNotFound());
        mockMvc.perform(pay(billId, ownerToken, "{\"method\":\"CARD\"}")).andExpect(status().isBadRequest());
        assertThat(billRepository.findById(billId).orElseThrow().getStatus()).isEqualTo(BillStatus.GENERATED);
        assertThat(paymentRepository.findByBillIdOrderByIdAsc(billId)).isEmpty();

        // The gateway declines: 402 in the shared error format, the attempt is saved, the bill stays unpaid.
        String declinedBody = mockMvc.perform(pay(billId, ownerToken, declined))
                .andExpect(status().isPaymentRequired())
                .andReturn().getResponse().getContentAsString();
        assertThat(declinedBody).contains("\"status\":402", "Insufficient funds");
        assertThat(billRepository.findById(billId).orElseThrow().getStatus()).isEqualTo(BillStatus.GENERATED);

        // A good payment settles the whole bill.
        String paidBody = mockMvc.perform(pay(billId, ownerToken, good))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        assertThat(paidBody).contains("\"status\":\"SUCCESS\"", "\"method\":\"MOBILE_BANKING\"", "MOCK-")
                .doesNotContain("01712345678");
        assertThat(billRepository.findById(billId).orElseThrow().getStatus()).isEqualTo(BillStatus.PAID);

        // Paying again is a 409 and nothing new is saved.
        mockMvc.perform(pay(billId, ownerToken, good)).andExpect(status().isConflict());
        List<Payment> payments = paymentRepository.findByBillIdOrderByIdAsc(billId);
        assertThat(payments).extracting(Payment::getStatus).containsExactly(PaymentStatus.FAILED, PaymentStatus.SUCCESS);
        assertThat(payments.get(1).getAmount()).isEqualByComparingTo("300.00");

        // Only an admin can list payments.
        String all = mockMvc.perform(get("/api/admin/payments").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(all).contains("\"status\":\"FAILED\"", "\"status\":\"SUCCESS\"", "\"billId\":" + billId);
        mockMvc.perform(get("/api/admin/payments").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isForbidden());
    }
}
