package ua.garage.lelviv.parking.dto;

import java.time.Instant;
import java.util.UUID;
import ua.garage.lelviv.parking.entity.ParkingSessionStatus;

public record ParkingSessionResponse(
        UUID id,
        UUID vehicleId,
        String licensePlate,
        String vehicleLabel,
        Long parkingLotId,
        String parkingLotDisplayName,
        Short zone,
        Long hourlyRateKopiyok,
        ParkingSessionStatus status,
        Instant startTime,
        Instant endTime,
        Long totalPaidKopiyok) {}
