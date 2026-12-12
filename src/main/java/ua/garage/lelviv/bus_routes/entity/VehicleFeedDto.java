package ua.garage.lelviv.bus_routes.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record VehicleFeedDto(Instant feedTimestamp, String gtfsRealtimeVersion, List<VehiclePositionDto> vehicles) {
    public record VehiclePositionDto(
            String entityId,
            VehicleInfo vehicle,
            TripInfo trip,
            GeoPosition position,
            String currentStatus,
            String stopId,
            Integer currentStopSequence,
            Instant recordedAt) {}

    public record VehicleInfo(String id, String label, String licensePlate) {}

    public record TripInfo(
            String tripId,
            String routeId,
            Integer directionId,
            String startTime,
            String startDate,
            String scheduleRelationship) {}

    public record GeoPosition(
            BigDecimal latitude,
            BigDecimal longitude,
            Double bearingDegrees,
            Double speedMetersPerSecond,
            Double odometerMeters) {}
}
