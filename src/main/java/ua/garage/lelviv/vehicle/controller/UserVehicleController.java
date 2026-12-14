package ua.garage.lelviv.vehicle.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.garage.lelviv.authorization.entities.User;
import ua.garage.lelviv.vehicle.dto.AddVehicleRequest;
import ua.garage.lelviv.vehicle.dto.VehicleResponse;
import ua.garage.lelviv.vehicle.service.UserVehicleService;

@RestController
@RequestMapping("/api/v1/vehicles")
@RequiredArgsConstructor
public class UserVehicleController {

    private final UserVehicleService vehicleService;

    @GetMapping
    public List<VehicleResponse> getMyVehicles(@AuthenticationPrincipal User currentUser) {
        return vehicleService.getUserVehicles(currentUser.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse addVehicle(
            @Valid @RequestBody AddVehicleRequest request, @AuthenticationPrincipal User currentUser) {
        return vehicleService.addVehicle(currentUser.getId(), request);
    }

    @DeleteMapping("/{vehicleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVehicle(@PathVariable UUID vehicleId, @AuthenticationPrincipal User currentUser) {
        vehicleService.deleteVehicle(vehicleId, currentUser.getId());
    }
}
