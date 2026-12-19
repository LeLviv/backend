package ua.garage.lelviv.fine.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.garage.lelviv.authorization.entities.User;
import ua.garage.lelviv.fine.dto.FinePaymentResponse;
import ua.garage.lelviv.fine.dto.FineResponse;
import ua.garage.lelviv.fine.entity.FineStatus;
import ua.garage.lelviv.fine.entity.FineType;
import ua.garage.lelviv.fine.service.FineService;

@RestController
@RequestMapping("/api/v1/fines")
@RequiredArgsConstructor
public class FineController {

    private final FineService fineService;

    @GetMapping("/my")
    public List<FineResponse> getMyFines(
            @AuthenticationPrincipal User currentUser,
            @RequestParam(required = false) FineStatus status,
            @RequestParam(required = false) FineType type,
            @RequestParam(required = false) String licensePlate) {
        return fineService.getMyFines(currentUser.getId(), status, type, licensePlate);
    }

    @GetMapping("/lookup")
    public FineResponse lookupFine(@RequestParam String number) {
        return fineService.lookupByNumber(number);
    }

    @GetMapping("/{fineId}")
    public FineResponse getFine(@PathVariable UUID fineId) {
        return fineService.getFineById(fineId);
    }

    @PostMapping("/{fineId}/pay")
    public FinePaymentResponse payFine(@PathVariable UUID fineId, @AuthenticationPrincipal User currentUser) {
        return fineService.payFine(fineId, currentUser.getId());
    }
}
