package ua.garage.lelviv.parking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ExtendParkingRequest(
        @NotNull(message = "Additional minutes are required")
        @Min(value = 15, message = "Minimum extension is 15 minutes")
        @Max(value = 1440, message = "Maximum extension is 1440 minutes")
        Integer additionalMinutes) {}
