package ua.garage.lelviv.payment.gateway;

import ua.garage.lelviv.payment.dto.PaymentStatus;

import java.util.UUID;

public interface PaymentGateway {
    GatewayInvoiceResult createInvoice(UUID paymentId, Long amountKopiyok, String description);
    PaymentStatus getInvoiceStatus(String externalInvoiceId);
}
