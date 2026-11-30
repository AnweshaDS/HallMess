package com.hallmess.payment.service;

import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.entity.BillStatus;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.common.exception.ConflictException;
import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.payment.dto.PaymentRequest;
import com.hallmess.payment.dto.PaymentResponse;
import com.hallmess.payment.entity.Payment;
import com.hallmess.payment.entity.PaymentMethod;
import com.hallmess.payment.entity.PaymentStatus;
import com.hallmess.payment.exception.PaymentDeclinedException;
import com.hallmess.payment.gateway.GatewayCharge;
import com.hallmess.payment.gateway.GatewayResult;
import com.hallmess.payment.gateway.PaymentGateway;
import com.hallmess.payment.repository.PaymentRepository;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-28T04:00:00Z"), ZoneId.of("Asia/Dhaka"));
    private static final long OWNER_USER_ID = 7L;
    private static final long BILL_ID = 10L;

    private BillRepository billRepository;
    private PaymentRepository paymentRepository;
    private PaymentGateway gateway;
    private PaymentService service;
    private Bill bill;

    @BeforeEach
    void setUp() {
        billRepository = mock(BillRepository.class);
        paymentRepository = mock(PaymentRepository.class);
        gateway = mock(PaymentGateway.class);
        // A real TransactionTemplate over a mocked manager simply runs the callback.
        TransactionTemplate transactionTemplate = new TransactionTemplate(mock(PlatformTransactionManager.class));
        service = new PaymentService(billRepository, paymentRepository, gateway, transactionTemplate, FIXED_CLOCK);

        User owner = new User("Rahim", "rahim@test.local", "hash", LocalDateTime.of(2026, 1, 1, 0, 0));
        ReflectionTestUtils.setField(owner, "id", OWNER_USER_ID);
        Resident resident = new Resident(owner, "2107001", "A-1", "Hall One");
        bill = new Bill(resident, LocalDate.of(2026, 10, 1), LocalDateTime.of(2026, 11, 1, 2, 0));
        bill.addItem(BillItemType.FIXED_CHARGE, "Hall fee", 1, new BigDecimal("300.00"), new BigDecimal("300.00"));

        when(billRepository.findByIdForUpdate(BILL_ID)).thenReturn(Optional.of(bill));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private PaymentRequest request() {
        return new PaymentRequest(PaymentMethod.MOBILE_BANKING, "01712345678");
    }

    @Test
    void pay_approvedByGateway_marksBillPaidAndStoresSuccessfulPayment() {
        when(gateway.charge(any(GatewayCharge.class))).thenReturn(GatewayResult.approved("TXN-1"));

        PaymentResponse response = service.pay(BILL_ID, OWNER_USER_ID, request());

        assertThat(response.status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(response.reference()).isEqualTo("TXN-1");
        assertThat(response.amount()).isEqualByComparingTo("300.00");
        assertThat(response.paidAt()).isEqualTo(LocalDateTime.of(2026, 11, 28, 10, 0));
        assertThat(bill.getStatus()).isEqualTo(BillStatus.PAID);

        ArgumentCaptor<GatewayCharge> charge = ArgumentCaptor.forClass(GatewayCharge.class);
        verify(gateway).charge(charge.capture());
        assertThat(charge.getValue().amount()).isEqualByComparingTo("300.00");
        assertThat(charge.getValue().account()).isEqualTo("01712345678");
        assertThat(charge.getValue().method()).isEqualTo(PaymentMethod.MOBILE_BANKING);
    }

    @Test
    void pay_declinedByGateway_savesFailedAttempt_leavesBillUnpaid_andReportsTheDecline() {
        when(gateway.charge(any(GatewayCharge.class))).thenReturn(GatewayResult.declined("Insufficient funds"));

        assertThatThrownBy(() -> service.pay(BILL_ID, OWNER_USER_ID, request()))
                .isInstanceOf(PaymentDeclinedException.class)
                .hasMessageContaining("Insufficient funds");

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(saved.getValue().getFailureReason()).isEqualTo("Insufficient funds");
        assertThat(saved.getValue().getReference()).isNull();
        assertThat(bill.getStatus()).isEqualTo(BillStatus.GENERATED);
    }

    @Test
    void pay_byAnotherUser_isDeniedAndTheGatewayIsNeverCalled() {
        assertThatThrownBy(() -> service.pay(BILL_ID, 99L, request()))
                .isInstanceOf(AccessDeniedException.class);

        verify(gateway, never()).charge(any(GatewayCharge.class));
        verify(paymentRepository, never()).save(any(Payment.class));
        assertThat(bill.getStatus()).isEqualTo(BillStatus.GENERATED);
    }

    @Test
    void pay_alreadyPaidBill_isConflictAndTheGatewayIsNeverCalled() {
        bill.markPaid();

        assertThatThrownBy(() -> service.pay(BILL_ID, OWNER_USER_ID, request()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already paid");

        verify(gateway, never()).charge(any(GatewayCharge.class));
    }

    @Test
    void pay_unknownBill_isNotFound() {
        when(billRepository.findByIdForUpdate(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.pay(404L, OWNER_USER_ID, request()))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(gateway, never()).charge(any(GatewayCharge.class));
    }
}
