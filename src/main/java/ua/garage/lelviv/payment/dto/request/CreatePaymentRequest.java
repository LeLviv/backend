package ua.garage.lelviv.payment.dto.request;

import ua.garage.lelviv.payment.dto.PaymentReferenceType;

public record CreatePaymentRequest (
    Long userId,
    Long amountKopiyok,
    PaymentReferenceType referenceType,
    String referenceId,
    String description
) {
    public CreatePaymentRequest {
        if(amountKopiyok == null || amountKopiyok <= 0) {
            throw new IllegalArgumentException("You can not pay 0 or less kopiyok");
        }
    }
}
