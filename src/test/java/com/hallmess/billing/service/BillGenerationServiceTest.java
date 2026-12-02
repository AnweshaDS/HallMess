package com.hallmess.billing.service;

import com.hallmess.billing.dto.GenerateBillsResponse;
import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.entity.BillStatus;
import com.hallmess.billing.entity.FixedCharge;
import com.hallmess.billing.entity.FixedChargeType;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.billing.repository.FixedChargeRepository;
import com.hallmess.common.exception.BadRequestException;
import com.hallmess.meal.entity.MealType;
import com.hallmess.selection.repository.MealOffPeriodRepository;
import com.hallmess.token.TokenUsageService;
import com.hallmess.token.dto.UsedMealView;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.entity.User;
import com.hallmess.user.repository.ResidentRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BillGenerationServiceTest {

    // "Today" is 28 November 2026, so October 2026 is a finished month and December 2026 is the future.
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-28T04:00:00Z"), ZoneId.of("Asia/Dhaka"));
    private static final YearMonth OCTOBER = YearMonth.of(2026, 10);
    private static final LocalDate OCT_FIRST = LocalDate.of(2026, 10, 1);
    private static final LocalDate OCT_LAST = LocalDate.of(2026, 10, 31);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 28, 10, 0);

    private ResidentRepository residentRepository;
    private BillRepository billRepository;
    private FixedChargeRepository fixedChargeRepository;
    private MealOffPeriodRepository mealOffPeriodRepository;
    private TokenUsageService tokenUsageService;
    private SimpleMeterRegistry meterRegistry;
    private BillGenerationService service;
    private Resident resident;

    @BeforeEach
    void setUp() {
        residentRepository = mock(ResidentRepository.class);
        billRepository = mock(BillRepository.class);
        fixedChargeRepository = mock(FixedChargeRepository.class);
        mealOffPeriodRepository = mock(MealOffPeriodRepository.class);
        tokenUsageService = mock(TokenUsageService.class);
        meterRegistry = new SimpleMeterRegistry();
        // A real TransactionTemplate over a mocked manager simply runs the callback.
        TransactionTemplate transactionTemplate = new TransactionTemplate(mock(PlatformTransactionManager.class));
        service = new BillGenerationService(residentRepository, billRepository, fixedChargeRepository,
                mealOffPeriodRepository, tokenUsageService, new BillCalculator(), transactionTemplate,
                meterRegistry, FIXED_CLOCK);

        User user = new User("Rahim", "rahim@test.local", "hash", LocalDateTime.of(2026, 1, 1, 0, 0));
        resident = new Resident(user, "2107001", "A-1", "Hall One");
        ReflectionTestUtils.setField(resident, "id", 5L);
        when(residentRepository.findAll()).thenReturn(List.of(resident));
        when(residentRepository.getReferenceById(5L)).thenReturn(resident);
        when(billRepository.save(any(Bill.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(billRepository.findForUpdate(5L, OCT_FIRST)).thenReturn(Optional.empty());
        when(tokenUsageService.findUsedMeals(5L, OCT_FIRST, OCT_LAST)).thenReturn(List.of());
        when(tokenUsageService.findUsedGuestMeals(5L, OCT_FIRST, OCT_LAST)).thenReturn(List.of());
        when(fixedChargeRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of());
        when(mealOffPeriodRepository.findByResidentId(5L)).thenReturn(List.of());
    }

    private UsedMealView lunch(int day) {
        return new UsedMealView(LocalDate.of(2026, 10, day), MealType.LUNCH, new BigDecimal("60.00"));
    }

    private FixedCharge hallFee() {
        return new FixedCharge("Hall fee", new BigDecimal("300.00"), FixedChargeType.MONTHLY_FLAT, true);
    }

    private Bill existingBill() {
        Bill bill = new Bill(resident, OCT_FIRST, LocalDateTime.of(2026, 10, 15, 2, 0));
        bill.addItem(BillItemType.FIXED_CHARGE, "Hall fee", 1, new BigDecimal("300.00"), new BigDecimal("300.00"));
        return bill;
    }

    @Test
    void generateForMonth_futureMonth_isRejectedAndNothingIsBilled() {
        assertThatThrownBy(() -> service.generateForMonth(YearMonth.of(2026, 12)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("future");

        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void generateForMonth_residentWhoAlreadyHasABill_isLeftUnchanged() {
        when(billRepository.existsByResidentIdAndBillingMonth(5L, OCT_FIRST)).thenReturn(true);

        GenerateBillsResponse response = service.generateForMonth(OCTOBER);

        assertThat(response.generated()).isZero();
        assertThat(response.alreadyExisting()).isEqualTo(1);
        assertThat(response.regenerate()).isFalse();
        verify(billRepository, never()).save(any(Bill.class));
        verify(billRepository, never()).findForUpdate(any(), any());
    }

    @Test
    void generateForMonth_savesBillWithItemsAndTotal_andCountsIt() {
        when(billRepository.existsByResidentIdAndBillingMonth(5L, OCT_FIRST)).thenReturn(false);
        when(tokenUsageService.findUsedMeals(5L, OCT_FIRST, OCT_LAST)).thenReturn(List.of(lunch(3), lunch(4)));
        when(fixedChargeRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of(hallFee()));

        GenerateBillsResponse response = service.generateForMonth(OCTOBER);

        assertThat(response.month()).isEqualTo("2026-10");
        assertThat(response.generated()).isEqualTo(1);

        ArgumentCaptor<Bill> captor = ArgumentCaptor.forClass(Bill.class);
        verify(billRepository).save(captor.capture());
        Bill bill = captor.getValue();
        assertThat(bill.getBillingMonth()).isEqualTo(OCT_FIRST);
        assertThat(bill.getStatus()).isEqualTo(BillStatus.GENERATED);
        assertThat(bill.getGeneratedAt()).isEqualTo(NOW);
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("420.00");
        assertThat(bill.getItems()).extracting(item -> item.getType(), item -> item.getQuantity())
                .containsExactly(tuple(BillItemType.MEAL, 2), tuple(BillItemType.FIXED_CHARGE, 1));
        assertThat(meterRegistry.counter("bills.generated").count()).isEqualTo(1.0);
    }

    @Test
    void generateForMonth_regenerate_recalculatesAnUnpaidBillFromTheLatestScans() {
        Bill bill = existingBill(); // total 300.00, written before the last meals were scanned
        when(billRepository.findForUpdate(5L, OCT_FIRST)).thenReturn(Optional.of(bill));
        when(tokenUsageService.findUsedMeals(5L, OCT_FIRST, OCT_LAST)).thenReturn(List.of(lunch(3), lunch(30)));
        when(fixedChargeRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of(hallFee()));

        GenerateBillsResponse response = service.generateForMonth(OCTOBER, true);

        assertThat(response.regenerated()).isEqualTo(1);
        assertThat(response.generated()).isZero();
        assertThat(response.skippedPaid()).isZero();
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("420.00");
        assertThat(bill.getItems()).extracting(item -> item.getType(), item -> item.getQuantity())
                .containsExactly(tuple(BillItemType.MEAL, 2), tuple(BillItemType.FIXED_CHARGE, 1));
        assertThat(bill.getGeneratedAt()).isEqualTo(NOW);
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void generateForMonth_regenerate_neverChangesAPaidBill() {
        Bill bill = existingBill();
        bill.markPaid();
        when(billRepository.findForUpdate(5L, OCT_FIRST)).thenReturn(Optional.of(bill));

        GenerateBillsResponse response = service.generateForMonth(OCTOBER, true);

        assertThat(response.skippedPaid()).isEqualTo(1);
        assertThat(response.regenerated()).isZero();
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("300.00");
        assertThat(bill.getItems()).hasSize(1);
        verify(tokenUsageService, never()).findUsedMeals(any(), any(), any());
    }

    @Test
    void generateForMonth_regenerate_stillCreatesAMissingBill() {
        when(tokenUsageService.findUsedMeals(5L, OCT_FIRST, OCT_LAST)).thenReturn(List.of(lunch(3)));

        GenerateBillsResponse response = service.generateForMonth(OCTOBER, true);

        assertThat(response.generated()).isEqualTo(1);
        assertThat(response.regenerated()).isZero();
        verify(billRepository).save(any(Bill.class));
    }
}
