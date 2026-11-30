package com.hallmess.payment.gateway;

import com.hallmess.payment.entity.PaymentMethod;
import com.hallmess.payment.gateway.mock.MockPaymentGatewayAdapter;
import com.hallmess.payment.gateway.mock.MockPaymentProvider;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MockPaymentGatewayAdapterTest {

    @Test
    void charge_translatesAmountToMinorUnitsAndMethodToChannel_andMapsApprovalToResult() {
        MockPaymentProvider provider = mock(MockPaymentProvider.class);
        when(provider.submitTransaction("01712345678", 30050L, "BDT", "MFS"))
                .thenReturn(new MockPaymentProvider.ProviderReceipt("TXN-42", "00", "Approved"));
        MockPaymentGatewayAdapter adapter = new MockPaymentGatewayAdapter(provider);

        GatewayResult result = adapter.charge(new GatewayCharge(
                new BigDecimal("300.50"), PaymentMethod.MOBILE_BANKING, "01712345678", "HallMess bill 2026-10"));

        verify(provider).submitTransaction("01712345678", 30050L, "BDT", "MFS");
        assertThat(result.approved()).isTrue();
        assertThat(result.reference()).isEqualTo("TXN-42");
        assertThat(result.failureReason()).isNull();
    }

    @Test
    void charge_withRealMockProvider_approvesNormalAccountsAndDeclinesAccountsStartingWithDecline() {
        MockPaymentGatewayAdapter adapter = new MockPaymentGatewayAdapter(new MockPaymentProvider());
        BigDecimal amount = new BigDecimal("120.00");

        GatewayResult approved = adapter.charge(new GatewayCharge(amount, PaymentMethod.CARD, "4111-1111", "bill"));
        GatewayResult declined = adapter.charge(new GatewayCharge(amount, PaymentMethod.CARD, "decline-me", "bill"));

        assertThat(approved.approved()).isTrue();
        assertThat(approved.reference()).startsWith("MOCK-");
        assertThat(declined.approved()).isFalse();
        assertThat(declined.reference()).isNull();
        assertThat(declined.failureReason()).isEqualTo("Insufficient funds");
    }
}
