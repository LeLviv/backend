package ua.garage.lelviv.bus_routes.controller;

import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;
import ua.garage.lelviv.bus_routes.entity.VehicleFilterRequest;
import ua.garage.lelviv.bus_routes.service.VehiclePositionService;

@RestController
@RequestMapping("/api/v1/vehicle")
@RequiredArgsConstructor
public class VehicleController {

    private final VehiclePositionService vehiclePositionService;

    @GetMapping
    public ResponseEntity<List<VehicleFeedDto.VehiclePositionDto>> getVehicles(
            @RequestParam(required = false) String routeShortName,
            @RequestParam(required = false) String routeId,
            @RequestParam(required = false) String vehicleId,
            @RequestParam(required = false) String fromStopId,
            @RequestParam(required = false) String toStopId,
            @RequestParam(defaultValue = "true") boolean requireStopOrder,
            @RequestParam(required = false) String currentStatus,
            @RequestParam(required = false) Instant minRecordedAt,
            @RequestParam(required = false) List<String> stopIds) {
        VehicleFilterRequest filter = new VehicleFilterRequest(
                routeShortName,
                routeId,
                vehicleId,
                fromStopId,
                toStopId,
                requireStopOrder,
                currentStatus,
                minRecordedAt,
                stopIds);
        return ResponseEntity.ok(vehiclePositionService.getVehicles(filter));
    }

    @GetMapping("/{vehicleId}")
    public ResponseEntity<VehicleFeedDto.VehiclePositionDto> getVehicleById(@PathVariable String vehicleId) {
        return ResponseEntity.ok(vehiclePositionService.getVehicleById(vehicleId));
    }
}
