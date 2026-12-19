package ua.garage.lelviv.fine.dto;

import java.util.UUID;

public record FinePaymentResponse(UUID paymentId, String checkoutUrl, Long amountKopiyok, boolean discountApplied) {}
