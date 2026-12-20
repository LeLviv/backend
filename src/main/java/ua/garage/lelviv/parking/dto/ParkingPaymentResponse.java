package ua.garage.lelviv.parking.dto;

import java.util.UUID;

public record ParkingPaymentResponse(
        UUID sessionId,
        UUID orderId,
        UUID paymentId,
        String checkoutUrl,
        Long amountKopiyok,
        Integer durationMinutes) {}
