package com.hallmess.payment.gateway;

import com.hallmess.payment.entity.PaymentMethod;

import java.math.BigDecimal;

/** What HallMess asks a payment gateway to charge, in HallMess's own terms. */
public record GatewayCharge(BigDecimal amount, PaymentMethod method, String account, String description) {
}
