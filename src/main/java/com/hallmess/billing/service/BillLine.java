package com.hallmess.billing.service;

import com.hallmess.billing.entity.BillItemType;

import java.math.BigDecimal;

/** A calculated bill line before it is saved. amount is negative for a REBATE. */
public record BillLine(BillItemType type, String description, int quantity,
                       BigDecimal unitAmount, BigDecimal amount) {
}
