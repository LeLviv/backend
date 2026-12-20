package ua.garage.lelviv.leocard.dto;

import java.time.Instant;
import java.util.UUID;

public record LeocardResponse(
        UUID id, String cardNumber, String label, Long balanceKopiyok, Instant createdAt) {}