package ua.garage.lelviv.payment.gateway;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.payment.dto.PaymentStatus;

import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements  PaymentGateway{
    @Override
    public GatewayInvoiceResult createInvoice(UUID paymentId, Long amountKopiyok, String description) {
        String fakeInvoiceId = "mock_inv_" + UUID.randomUUID();
        String fakeUrl = "https://mock-pay.local/checkout/" + fakeInvoiceId;
        return new GatewayInvoiceResult(fakeInvoiceId, fakeUrl);
    }

    @Override
    public PaymentStatus getInvoiceStatus(String externalInvoiceId) {
        return PaymentStatus.PENDING;
    }
}
