package ua.garage.lelviv.parking.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.garage.lelviv.authorization.entities.User;
import ua.garage.lelviv.parking.dto.*;
import ua.garage.lelviv.parking.service.ParkingService;

@RestController
@RequestMapping("/api/v1/parking")
@RequiredArgsConstructor
public class ParkingController {

    private final ParkingService parkingService;

    @GetMapping("/lots")
    public List<ParkingLotResponse> getParkingLots(@RequestParam(required = false) String search) {
        return parkingService.getParkingLots(search);
    }

    @GetMapping("/sessions/active")
    public List<ParkingSessionResponse> getActiveSessions(
            @AuthenticationPrincipal User currentUser, @RequestParam(required = false) UUID vehicleId) {
        return parkingService.getActiveSessions(currentUser.getId(), vehicleId);
    }

    @GetMapping("/sessions/history")
    public List<ParkingSessionResponse> getHistory(@AuthenticationPrincipal User currentUser) {
        return parkingService.getSessionHistory(currentUser.getId());
    }

    @GetMapping("/sessions/{sessionId}")
    public ParkingSessionResponse getSession(@PathVariable UUID sessionId, @AuthenticationPrincipal User currentUser) {
        return parkingService.getSession(sessionId, currentUser.getId());
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public ParkingPaymentResponse startParking(
            @Valid @RequestBody StartParkingRequest request, @AuthenticationPrincipal User currentUser) {
        return parkingService.startParking(currentUser.getId(), request);
    }

    @PostMapping("/sessions/{sessionId}/extend")
    public ParkingPaymentResponse extendParking(
            @PathVariable UUID sessionId,
            @Valid @RequestBody ExtendParkingRequest request,
            @AuthenticationPrincipal User currentUser) {
        return parkingService.extendParking(sessionId, currentUser.getId(), request);
    }
}
