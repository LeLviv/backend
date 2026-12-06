package ua.garage.lelviv.payment.controller;


import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ua.garage.lelviv.authorization.entities.User;
import ua.garage.lelviv.payment.dto.PaymentStatusResponse;
import ua.garage.lelviv.payment.service.PaymentService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/{paymentId}/status")
    public PaymentStatusResponse getStatus(
            @PathVariable UUID paymentId,
            @AuthenticationPrincipal User currentUser
            ) {
        return paymentService.getPaymentStatus(paymentId, currentUser.getId());
    }
}
