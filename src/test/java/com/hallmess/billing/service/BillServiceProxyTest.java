package com.hallmess.billing.service;

import com.hallmess.billing.dto.BillResponse;
import com.hallmess.billing.entity.BillStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BillServiceProxyTest {

    private static final long BILL_ID = 10L;
    private static final long OWNER = 7L;
    private static final long STRANGER = 99L;

    private BillService target;
    private BillServiceProxy proxy;

    @BeforeEach
    void setUp() {
        target = mock(BillService.class);
        proxy = new BillServiceProxy(target);
        when(target.ownerUserId(BILL_ID)).thenReturn(OWNER);
    }

    private BillResponse bill(BillStatus status) {
        return new BillResponse(BILL_ID, "2026-10", new BigDecimal("300.00"), status,
                LocalDateTime.of(2026, 11, 1, 2, 0), List.of());
    }

    private BillViewer resident(long userId) {
        return new BillViewer(userId, false);
    }

    private BillViewer manager() {
        return new BillViewer(1L, true);
    }

    @Test
    void getBill_ownerReadsOwnBill_throughTheTarget() {
        BillResponse unpaid = bill(BillStatus.GENERATED);
        when(target.getBill(BILL_ID, resident(OWNER))).thenReturn(unpaid);

        assertThat(proxy.getBill(BILL_ID, resident(OWNER))).isSameAs(unpaid);
    }

    @Test
    void getBill_residentReadingSomeoneElsesBill_isDeniedAndTheBillIsNeverLoaded() {
        assertThatThrownBy(() -> proxy.getBill(BILL_ID, resident(STRANGER)))
                .isInstanceOf(AccessDeniedException.class);

        verify(target, never()).getBill(any(), any());
    }

    @Test
    void getBill_managerOrAdmin_canReadAnyBill_withoutAnOwnerLookup() {
        BillResponse unpaid = bill(BillStatus.GENERATED);
        when(target.getBill(BILL_ID, manager())).thenReturn(unpaid);

        assertThat(proxy.getBill(BILL_ID, manager())).isSameAs(unpaid);

        verify(target, never()).ownerUserId(any());
    }

    @Test
    void getBill_paidBill_isCached_soTheSecondReadDoesNotReachTheTarget() {
        when(target.getBill(BILL_ID, resident(OWNER))).thenReturn(bill(BillStatus.PAID));

        BillResponse first = proxy.getBill(BILL_ID, resident(OWNER));
        BillResponse second = proxy.getBill(BILL_ID, resident(OWNER));

        assertThat(second).isSameAs(first);
        verify(target, times(1)).getBill(any(), any());
        verify(target, times(1)).ownerUserId(BILL_ID);
    }

    @Test
    void getBill_unpaidBill_isNeverCached_soANewPaymentOrRegenerationIsAlwaysSeen() {
        when(target.getBill(BILL_ID, resident(OWNER)))
                .thenReturn(bill(BillStatus.GENERATED), bill(BillStatus.PAID));

        assertThat(proxy.getBill(BILL_ID, resident(OWNER)).status()).isEqualTo(BillStatus.GENERATED);
        assertThat(proxy.getBill(BILL_ID, resident(OWNER)).status()).isEqualTo(BillStatus.PAID);

        verify(target, times(2)).getBill(any(), any());
    }

    @Test
    void getBill_cachedPaidBill_isStillProtectedByTheOwnershipCheck() {
        when(target.getBill(BILL_ID, resident(OWNER))).thenReturn(bill(BillStatus.PAID));
        proxy.getBill(BILL_ID, resident(OWNER)); // now cached

        assertThatThrownBy(() -> proxy.getBill(BILL_ID, resident(STRANGER)))
                .isInstanceOf(AccessDeniedException.class);
    }
}
