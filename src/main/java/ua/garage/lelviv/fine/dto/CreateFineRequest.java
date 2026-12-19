package ua.garage.lelviv.fine.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import ua.garage.lelviv.fine.entity.FineType;

public record CreateFineRequest(
        @NotBlank(message = "Fine number must not be blank")
        @Size(max = 64, message = "Fine number must not exceed 64 characters")
        String fineNumber,

        @NotNull(message = "Fine type is required") FineType fineType,

        @Size(max = 32, message = "License plate is too long")
        String licensePlate,

        @NotNull(message = "Amount is required") @Positive(message = "Amount must be greater than zero")
        Long amountKopiyok,

        @NotBlank(message = "Violation title must not be blank")
        @Size(max = 255, message = "Violation title must not exceed 255 characters")
        String violationTitle,

        String violationDetails,

        @Size(max = 64, message = "Article code must not exceed 64 characters")
        String articleCode,

        @Size(max = 255, message = "Location must not exceed 255 characters")
        String location,

        Instant issuedAt,
        Instant dueDate,
        Boolean earlyDiscountEnabled) {}
