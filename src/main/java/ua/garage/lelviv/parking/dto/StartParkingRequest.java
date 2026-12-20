package ua.garage.lelviv.parking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record StartParkingRequest(
        @NotNull(message = "Vehicle id is required") UUID vehicleId,
        @NotNull(message = "Parking lot id is required") Long parkingLotId,

        @NotNull(message = "Duration is required")
        @Min(value = 15, message = "Minimum parking duration is 15 minutes")
        @Max(value = 1440, message = "Maximum parking duration is 1440 minutes")
        Integer durationMinutes) {}
