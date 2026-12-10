package ua.garage.lelviv.bus_routes.entity;

import java.time.Instant;
import java.util.List;

public record VehicleFilterRequest(
        String routeShortName,
        String routeId,
        String vehicleId,
        String fromStopId,
        String toStopId,
        boolean requireStopOrder,
        String currentStatus,
        Instant minRecordedAt,
        List<String> stopIds) {
    public static VehicleFilterRequest empty() {
        return new VehicleFilterRequest(null, null, null, null, null, true, null, null, null);
    }
}
