package ua.garage.lelviv.leocard.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TopupLeocardRequest(
        @NotNull(message = "Amount is required")
        @Min(value = 100, message = "Minimum top-up amount is 100 kopiyok (1 UAH)")
        @Max(value = 1_000_000, message = "Maximum top-up amount is 1 000 000 kopiyok (10 000 UAH)")
        Long amountKopiyok) {}
