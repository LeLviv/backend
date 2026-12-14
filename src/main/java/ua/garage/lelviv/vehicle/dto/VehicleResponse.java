package ua.garage.lelviv.vehicle.dto;

import java.time.Instant;
import java.util.UUID;

public record VehicleResponse(UUID id, String licensePlate, String label, Instant createdAt) {}
