package com.hallmess.billing.dto;

import com.hallmess.billing.entity.FixedCharge;
import com.hallmess.billing.entity.FixedChargeType;

import java.math.BigDecimal;

public record FixedChargeResponse(Long id, String name, BigDecimal amount, FixedChargeType type, boolean active) {

    public static FixedChargeResponse from(FixedCharge charge) {
        return new FixedChargeResponse(charge.getId(), charge.getName(), charge.getAmount(),
                charge.getType(), charge.isActive());
    }
}
