package ua.garage.lelviv.bus_routes.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;
import ua.garage.lelviv.bus_routes.service.VehiclePositionService;

@RestController
@RequestMapping("/api/v1/vehicle")
@RequiredArgsConstructor
public class VehicleController {

    private final VehiclePositionService service;

    @GetMapping
    public ResponseEntity<VehicleFeedDto> getAllVehicles() {
        return ResponseEntity.ok(service.getAllVehicles());
    }
}
