package com.hallmess.payment.gateway.mock;

import com.hallmess.payment.entity.PaymentMethod;
import com.hallmess.payment.gateway.GatewayCharge;
import com.hallmess.payment.gateway.GatewayResult;
import com.hallmess.payment.gateway.PaymentGateway;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The Adapter: makes MockPaymentProvider usable as a PaymentGateway. It translates the amount to minor units,
 * the payment method to the provider's channel code, and the provider's status code back to approved or declined.
 */
@Component
public class MockPaymentGatewayAdapter implements PaymentGateway {

    private static final String CURRENCY = "BDT";
    private static final String APPROVED_CODE = "00";

    private final MockPaymentProvider provider;

    public MockPaymentGatewayAdapter(MockPaymentProvider provider) {
        this.provider = provider;
    }

    @Override
    public GatewayResult charge(GatewayCharge charge) {
        MockPaymentProvider.ProviderReceipt receipt = provider.submitTransaction(
                charge.account(), toMinorUnits(charge.amount()), CURRENCY, channelFor(charge.method()));

        if (APPROVED_CODE.equals(receipt.statusCode())) {
            return GatewayResult.approved(receipt.transactionId());
        }
        return GatewayResult.declined(receipt.statusText());
    }

    private static long toMinorUnits(BigDecimal amount) {
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String channelFor(PaymentMethod method) {
        return switch (method) {
            case CARD -> "CARD";
            case MOBILE_BANKING -> "MFS";
            case BANK_TRANSFER -> "ACH";
        };
    }
}
