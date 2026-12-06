package ua.garage.lelviv.payment.dto;

import java.util.UUID;

public record PaymentStatusResponse(
        UUID paymentId,
        PaymentStatus status,
        Long amountKopiyok,
        PaymentReferenceType referenceType,
        String referenceId
) {
}
