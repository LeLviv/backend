package ua.garage.lelviv.fine.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import ua.garage.lelviv.fine.dto.CreateFineRequest;
import ua.garage.lelviv.fine.dto.FineResponse;
import ua.garage.lelviv.fine.service.FineService;

@RestController
@RequestMapping("/api/v1/admin/fines")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminFineController {

    private final FineService fineService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FineResponse createFine(@Valid @RequestBody CreateFineRequest request) {
        return fineService.createFine(request);
    }

    @PatchMapping("/{fineId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelFine(@PathVariable UUID fineId) {
        fineService.cancelFine(fineId);
    }
}
