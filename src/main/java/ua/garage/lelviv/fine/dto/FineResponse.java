package ua.garage.lelviv.fine.dto;

import java.time.Instant;
import java.util.UUID;
import ua.garage.lelviv.fine.entity.FineStatus;
import ua.garage.lelviv.fine.entity.FineType;

public record FineResponse(
        UUID id,
        String fineNumber,
        FineType fineType,
        String licensePlate,
        FineStatus status,
        Long originalAmountKopiyok,
        Long payableAmountKopiyok,
        boolean discountActive,
        Instant discountUntil,
        String violationTitle,
        String violationDetails,
        String articleCode,
        String location,
        Instant issuedAt,
        Instant dueDate,
        Instant paidAt) {}
