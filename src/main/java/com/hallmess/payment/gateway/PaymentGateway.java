package com.hallmess.payment.gateway;

/**
 * The only payment interface the rest of HallMess knows (the Target of the Adapter pattern).
 * Swapping the payment provider means writing one new adapter; PaymentService does not change.
 */
public interface PaymentGateway {

    GatewayResult charge(GatewayCharge charge);
}
