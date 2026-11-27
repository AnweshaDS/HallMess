package com.hallmess.billing.dto;

import com.hallmess.billing.entity.FixedChargeType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** active is optional: it defaults to true on create and keeps its value on update. */
public record FixedChargeRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal amount,
        @NotNull FixedChargeType type,
        Boolean active) {
}
