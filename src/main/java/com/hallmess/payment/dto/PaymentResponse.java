package com.hallmess.payment.dto;

import com.hallmess.payment.entity.Payment;
import com.hallmess.payment.entity.PaymentMethod;
import com.hallmess.payment.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(Long id, Long billId, BigDecimal amount, PaymentMethod method, String reference,
                              LocalDateTime paidAt, PaymentStatus status, String failureReason) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.getId(), payment.getBill().getId(), payment.getAmount(),
                payment.getMethod(), payment.getReference(), payment.getPaidAt(), payment.getStatus(),
                payment.getFailureReason());
    }
}
