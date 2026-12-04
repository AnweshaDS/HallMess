package com.hallmess.billing.controller;

import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillItem;
import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.entity.FixedCharge;
import com.hallmess.billing.entity.FixedChargeType;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.billing.repository.FixedChargeRepository;
import com.hallmess.meal.entity.MealType;
import com.hallmess.selection.entity.MealOffPeriod;
import com.hallmess.selection.repository.MealOffPeriodRepository;
import com.hallmess.support.AbstractIntegrationTest;
import com.hallmess.token.TokenUsageService;
import com.hallmess.token.dto.UsedGuestMealView;
import com.hallmess.token.dto.UsedMealView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Billing end to end. Resident, fixed charges and meal-off periods are real database rows; the scanned-token
 * numbers come from a mocked TokenUsageService, so the arithmetic is exact and does not depend on token setup.
 * February 2025 is used on purpose: it has 28 days and is always in the past.
 */
class BillingApiIntegrationTest extends AbstractIntegrationTest {

    private static final Pattern TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");
    private static final Pattern ID = Pattern.compile("\"id\":(\\d+)");
    private static final LocalDate FEB_FIRST = LocalDate.of(2025, 2, 1);
    private static final LocalDate FEB_LAST = LocalDate.of(2025, 2, 28);

    @MockitoBean
    private TokenUsageService tokenUsageService;

    @Autowired
    private FixedChargeRepository fixedChargeRepository;
    @Autowired
    private MealOffPeriodRepository mealOffPeriodRepository;
    @Autowired
    private BillRepository billRepository;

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

    private List<UsedMealView> lunches(int count) {
        List<UsedMealView> meals = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            meals.add(new UsedMealView(LocalDate.of(2025, 2, 3 + i), MealType.LUNCH, new BigDecimal("60.00")));
        }
        return meals;
    }

    private void stubUsage(long residentId, List<UsedMealView> meals) {
        // Two dinners are always part of the usage, so only the lunches change between runs.
        List<UsedMealView> all = new ArrayList<>(meals);
        all.add(new UsedMealView(LocalDate.of(2025, 2, 3), MealType.DINNER, new BigDecimal("55.50")));
        all.add(new UsedMealView(LocalDate.of(2025, 2, 4), MealType.DINNER, new BigDecimal("55.50")));
        when(tokenUsageService.findUsedMeals(eq(residentId), eq(FEB_FIRST), eq(FEB_LAST))).thenReturn(all);
    }

    private Bill febBill(long residentId) {
        return billRepository.findByResidentIdAndBillingMonth(residentId, FEB_FIRST).orElseThrow();
    }

    @Test
    void generateBills_chargesUsageGuestsFixedChargesAndRebates_isIdempotent_regeneratesUnpaid_andIsRoleProtected()
            throws Exception {
        // Known fixed charges only, so the total below is exact.
        fixedChargeRepository.deleteAll();
        fixedChargeRepository.save(new FixedCharge("Hall fee", new BigDecimal("300.00"), FixedChargeType.MONTHLY_FLAT, true));
        fixedChargeRepository.save(new FixedCharge("Utility", new BigDecimal("10.00"), FixedChargeType.PER_DAY, true));

        // A resident registers and logs in.
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "billing-" + suffix + "@test.local";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(("{\"fullName\":\"Billing Resident\",\"email\":\"%s\",\"password\":\"Password123\","
                                + "\"studentId\":\"B%s\",\"roomNo\":\"A-101\",\"hallName\":\"Hall One\"}").formatted(email, suffix)))
                .andExpect(status().isCreated());
        String residentToken = login(email, "Password123");
        String profile = mockMvc.perform(get("/api/residents/me").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Matcher idMatcher = ID.matcher(profile);
        assertThat(idMatcher.find()).isTrue();
        long residentId = Long.parseLong(idMatcher.group(1));

        // Five meal-off days (10-14 February), three lunches at 60, two dinners at 55.50, one guest lunch at 70.
        mealOffPeriodRepository.save(new MealOffPeriod(residentId, LocalDate.of(2025, 2, 10),
                LocalDate.of(2025, 2, 14), "Home visit"));
        stubUsage(residentId, lunches(3));
        when(tokenUsageService.findUsedGuestMeals(eq(residentId), eq(FEB_FIRST), eq(FEB_LAST))).thenReturn(List.of(
                new UsedGuestMealView(LocalDate.of(2025, 2, 6), MealType.LUNCH, new BigDecimal("70.00"))));

        // Only an ADMIN may generate; a resident gets 403. A future month is a 400.
        String adminToken = login(adminEmail, adminPassword);
        mockMvc.perform(post("/api/admin/bills/generate").param("month", "2025-02")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/bills/generate").param("month", "2999-01")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/bills/generate").param("month", "not-a-month")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // Generate: the resident gets a bill.
        String generated = mockMvc.perform(post("/api/admin/bills/generate").param("month", "2025-02")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(generated).contains("\"month\":\"2025-02\"", "\"regenerate\":false");

        // 180.00 + 111.00 meals, 70.00 guest, 300.00 flat, 280.00 per-day, minus 50.00 rebate = 891.00.
        Bill bill = febBill(residentId);
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("891.00");
        assertThat(bill.getItems()).hasSize(6);
        List<BillItem> rebates = bill.getItems().stream()
                .filter(item -> item.getType() == BillItemType.REBATE).toList();
        assertThat(rebates).hasSize(1);
        assertThat(rebates.get(0).getQuantity()).isEqualTo(5);
        assertThat(rebates.get(0).getAmount()).isEqualByComparingTo("-50.00");
        assertThat(bill.getItems()).filteredOn(item -> item.getType() == BillItemType.GUEST_MEAL).hasSize(1);

        // The resident sees the bill with its lines; an admin has no resident bills endpoint.
        String mine = mockMvc.perform(get("/api/bills/me").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(mine).contains("\"billingMonth\":\"2025-02\"", "\"status\":\"GENERATED\"",
                "\"type\":\"REBATE\"", "\"type\":\"GUEST_MEAL\"", "Rebate: Utility (5 meal-off days)");
        mockMvc.perform(get("/api/bills/me").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/bills/me")).andExpect(status().isUnauthorized());

        // Running it again changes nothing: nobody gets a second bill.
        String again = mockMvc.perform(post("/api/admin/bills/generate").param("month", "2025-02")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(again).contains("\"generated\":0");
        assertThat(billRepository.findByResidentIdOrderByBillingMonthDesc(residentId)).hasSize(1);

        // A fourth lunch is scanned late. Without regenerate the bill stays as it was...
        stubUsage(residentId, lunches(4));
        mockMvc.perform(post("/api/admin/bills/generate").param("month", "2025-02")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        assertThat(febBill(residentId).getTotalAmount()).isEqualByComparingTo("891.00");

        // ...a resident cannot regenerate...
        mockMvc.perform(post("/api/admin/bills/generate").param("month", "2025-02").param("regenerate", "true")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        // ...and with regenerate=true the unpaid bill picks it up: 891.00 + 60.00 = 951.00, still one bill.
        String regenerated = mockMvc.perform(post("/api/admin/bills/generate").param("month", "2025-02")
                        .param("regenerate", "true").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(regenerated).contains("\"regenerate\":true");
        assertThat(febBill(residentId).getTotalAmount()).isEqualByComparingTo("951.00");
        assertThat(febBill(residentId).getItems()).hasSize(6);
        assertThat(billRepository.findByResidentIdOrderByBillingMonthDesc(residentId)).hasSize(1);

        // Once the bill is paid it is final: a fifth lunch never reaches it, and it is counted as skipped.
        Bill paid = febBill(residentId);
        paid.markPaid();
        billRepository.save(paid);
        stubUsage(residentId, lunches(5));
        String skipped = mockMvc.perform(post("/api/admin/bills/generate").param("month", "2025-02")
                        .param("regenerate", "true").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(skipped).contains("\"skippedPaid\":1");
        assertThat(febBill(residentId).getTotalAmount()).isEqualByComparingTo("951.00");
    }
}
