package ua.garage.lelviv.leocard.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ua.garage.lelviv.authorization.entities.User;
import ua.garage.lelviv.leocard.dto.AddLeocardRequest;
import ua.garage.lelviv.leocard.dto.LeocardResponse;
import ua.garage.lelviv.leocard.dto.LeocardTopupResponse;
import ua.garage.lelviv.leocard.dto.TopupLeocardRequest;
import ua.garage.lelviv.leocard.service.LeocardService;

@RestController
@RequestMapping("/api/v1/leocards")
@RequiredArgsConstructor
public class LeocardController {

    private final LeocardService leocardService;

    @GetMapping
    public List<LeocardResponse> getMyCards(@AuthenticationPrincipal User currentUser) {
        return leocardService.getUserCards(currentUser.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeocardResponse addCard(
            @Valid @RequestBody AddLeocardRequest request, @AuthenticationPrincipal User currentUser) {
        return leocardService.addCard(currentUser.getId(), request);
    }

    @DeleteMapping("/{cardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCard(@PathVariable UUID cardId, @AuthenticationPrincipal User currentUser) {
        leocardService.deleteCard(cardId, currentUser.getId());
    }

    @PostMapping("/{cardId}/topups")
    @ResponseStatus(HttpStatus.CREATED)
    public LeocardTopupResponse topupCard(
            @PathVariable UUID cardId,
            @Valid @RequestBody TopupLeocardRequest request,
            @AuthenticationPrincipal User currentUser) {
        return leocardService.initiateTopup(cardId, currentUser.getId(), request);
    }
}
