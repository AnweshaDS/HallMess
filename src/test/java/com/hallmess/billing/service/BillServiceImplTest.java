package com.hallmess.billing.service;

import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillItemType;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.entity.User;
import com.hallmess.user.repository.ResidentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BillServiceImplTest {

    private BillRepository billRepository;
    private BillServiceImpl service;

    @BeforeEach
    void setUp() {
        billRepository = mock(BillRepository.class);
        service = new BillServiceImpl(billRepository, mock(ResidentRepository.class));
    }

    @Test
    void getBill_returnsTheBillWithItsLines() {
        User user = new User("Rahim", "rahim@test.local", "hash", LocalDateTime.of(2026, 1, 1, 0, 0));
        Bill bill = new Bill(new Resident(user, "2107001", "A-1", "Hall One"),
                LocalDate.of(2026, 10, 1), LocalDateTime.of(2026, 11, 1, 2, 0));
        bill.addItem(BillItemType.FIXED_CHARGE, "Hall fee", 1, new BigDecimal("300.00"), new BigDecimal("300.00"));
        when(billRepository.findWithItemsById(10L)).thenReturn(Optional.of(bill));

        var response = service.getBill(10L, new BillViewer(1L, true));

        assertThat(response.billingMonth()).isEqualTo("2026-10");
        assertThat(response.totalAmount()).isEqualByComparingTo("300.00");
        assertThat(response.items()).hasSize(1);
    }

    @Test
    void getBillAndOwnerUserId_forAnUnknownBill_areNotFound() {
        when(billRepository.findWithItemsById(404L)).thenReturn(Optional.empty());
        when(billRepository.findOwnerUserId(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getBill(404L, new BillViewer(1L, true)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.ownerUserId(404L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
