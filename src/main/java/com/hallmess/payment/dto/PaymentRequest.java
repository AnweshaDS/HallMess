package com.hallmess.payment.dto;

import com.hallmess.payment.entity.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The amount is not sent by the client: a payment always settles the whole bill, and the server reads the total.
 * The account (card, mobile wallet or bank account) goes to the gateway only and is never stored.
 */
public record PaymentRequest(@NotNull PaymentMethod method, @NotBlank @Size(max = 50) String account) {
}
