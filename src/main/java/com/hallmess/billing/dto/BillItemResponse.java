package com.hallmess.billing.dto;

import com.hallmess.billing.entity.BillItem;
import com.hallmess.billing.entity.BillItemType;

import java.math.BigDecimal;

public record BillItemResponse(BillItemType type, String description, int quantity,
                               BigDecimal unitAmount, BigDecimal amount) {

    public static BillItemResponse from(BillItem item) {
        return new BillItemResponse(item.getType(), item.getDescription(), item.getQuantity(),
                item.getUnitAmount(), item.getAmount());
    }
}
