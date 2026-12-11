package ua.garage.lelviv.payment.gateway;

import java.util.UUID;
import ua.garage.lelviv.payment.dto.PaymentStatus;

public interface PaymentGateway {
    GatewayInvoiceResult createInvoice(UUID paymentId, Long amountKopiyok, String description);

    PaymentStatus getInvoiceStatus(String externalInvoiceId);
}
