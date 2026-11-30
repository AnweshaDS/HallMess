package com.hallmess.payment.gateway.mock;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

/**
 * Stands in for a third-party payment SDK (the Adaptee). It has its own vocabulary on purpose: amounts in
 * minor units, status codes and an account token. HallMess code never calls it directly.
 * <p>
 * Behaviour for the demo: any account is approved, except an account starting with DECLINE (insufficient funds).
 */
@Component
public class MockPaymentProvider {

    public record ProviderReceipt(String transactionId, String statusCode, String statusText) {
    }

    public ProviderReceipt submitTransaction(String accountToken, long amountMinorUnits,
                                             String currencyCode, String channel) {
        if (accountToken == null || accountToken.isBlank()) {
            return new ProviderReceipt(null, "40", "Invalid account");
        }
        if (amountMinorUnits <= 0) {
            return new ProviderReceipt(null, "13", "Invalid amount");
        }
        if (accountToken.trim().toUpperCase(Locale.ROOT).startsWith("DECLINE")) {
            return new ProviderReceipt(null, "51", "Insufficient funds");
        }
        return new ProviderReceipt("MOCK-" + UUID.randomUUID(), "00", "Approved");
    }
}
