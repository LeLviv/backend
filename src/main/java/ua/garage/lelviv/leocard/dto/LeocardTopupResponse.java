package ua.garage.lelviv.leocard.dto;

import java.util.UUID;

public record LeocardTopupResponse(
        UUID topupId, UUID paymentId, String checkoutUrl, Long amountKopiyok) {}