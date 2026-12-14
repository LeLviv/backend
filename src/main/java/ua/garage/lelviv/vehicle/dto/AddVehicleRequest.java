package ua.garage.lelviv.vehicle.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddVehicleRequest(
        @NotBlank(message = "License plate must not be blank") @Size(max = 32, message = "License plate is too long")
        String licensePlate,

        @Size(max = 64, message = "label must not exceed 64 characters")
        String label) {}
