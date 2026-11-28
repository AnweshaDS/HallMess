package com.hallmess.billing.dto;

import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/** billingMonth is written as YYYY-MM, for example 2026-10. */
public record BillResponse(Long id, String billingMonth, BigDecimal totalAmount, BillStatus status,
                           LocalDateTime generatedAt, List<BillItemResponse> items) {

    public static BillResponse from(Bill bill) {
        return new BillResponse(bill.getId(), YearMonth.from(bill.getBillingMonth()).toString(),
                bill.getTotalAmount(), bill.getStatus(), bill.getGeneratedAt(),
                bill.getItems().stream().map(BillItemResponse::from).toList());
    }
}
