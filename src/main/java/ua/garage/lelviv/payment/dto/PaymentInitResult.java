package ua.garage.lelviv.payment.dto;

import java.util.UUID;

public record PaymentInitResult(
        UUID paymentId,
        String checkoutUrl
) { }
