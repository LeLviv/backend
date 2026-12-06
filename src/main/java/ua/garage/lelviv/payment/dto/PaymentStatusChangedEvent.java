package ua.garage.lelviv.payment.dto;

import java.util.UUID;

public record PaymentStatusChangedEvent(
        UUID paymentId,
        PaymentReferenceType referenceType,
        String referenceId,
        PaymentStatus status
) {
}
