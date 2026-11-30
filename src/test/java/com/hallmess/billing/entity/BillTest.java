package com.hallmess.billing.entity;

import com.hallmess.user.entity.Resident;
import com.hallmess.user.entity.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BillTest {

    private Bill newBill() {
        User user = new User("Rahim", "rahim@test.local", "hash", LocalDateTime.of(2026, 1, 1, 0, 0));
        Resident resident = new Resident(user, "2107001", "A-1", "Hall One");
        Bill bill = new Bill(resident, LocalDate.of(2026, 10, 1), LocalDateTime.of(2026, 10, 15, 2, 0));
        bill.addItem(BillItemType.FIXED_CHARGE, "Hall fee", 1, new BigDecimal("300.00"), new BigDecimal("300.00"));
        bill.addItem(BillItemType.REBATE, "Rebate", 1, new BigDecimal("50.00"), new BigDecimal("-50.00"));
        return bill;
    }

    @Test
    void startRecalculation_clearsLinesAndTotal_andRecordsWhenItHappened() {
        Bill bill = newBill();
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("250.00");

        LocalDateTime later = LocalDateTime.of(2026, 11, 1, 2, 0);
        bill.startRecalculation(later);

        assertThat(bill.getItems()).isEmpty();
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("0.00");
        assertThat(bill.getGeneratedAt()).isEqualTo(later);
        assertThat(bill.getStatus()).isEqualTo(BillStatus.GENERATED);
    }

    @Test
    void startRecalculation_onAPaidBill_isRefusedAndChangesNothing() {
        Bill bill = newBill();
        bill.markPaid();

        assertThatThrownBy(() -> bill.startRecalculation(LocalDateTime.of(2026, 11, 1, 2, 0)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(bill.getItems()).hasSize(2);
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("250.00");
    }
}
