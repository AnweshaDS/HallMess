package com.hallmess.payment.gateway;

/** What HallMess gets back, in HallMess's own terms. */
public record GatewayResult(boolean approved, String reference, String failureReason) {

    public static GatewayResult approved(String reference) {
        return new GatewayResult(true, reference, null);
    }

    public static GatewayResult declined(String reason) {
        return new GatewayResult(false, null, reason);
    }
}
