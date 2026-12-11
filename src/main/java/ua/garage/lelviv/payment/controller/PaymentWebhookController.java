package ua.garage.lelviv.payment.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import ua.garage.lelviv.payment.gateway.MonobankDto;
import ua.garage.lelviv.payment.gateway.MonobankSignatureVerifier;
import ua.garage.lelviv.payment.service.WebhookProcessingService;

@Slf4j
@RestController
@RequestMapping("/api/v1/payments/webhooks/monobank")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "monobank")
public class PaymentWebhookController {

    private final MonobankSignatureVerifier signatureVerifier;
    private final WebhookProcessingService webhookProcessingService;
    private final ObjectMapper objectMapper;

    @PostMapping
    public ResponseEntity<Void> handleMonobankWebhook(
            @RequestBody byte[] rawBody, @RequestHeader(value = "X-Sign", required = false) String xSign) {
        if (!signatureVerifier.verify(rawBody, xSign)) {
            log.warn("Rejected Monobank webhook with invalid X-sign");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        try {
            var payload = objectMapper.readValue(rawBody, MonobankDto.WebhookPayload.class);
            webhookProcessingService.processMonobankWebhook(payload);
            return ResponseEntity.ok().build();
        } catch (JacksonException ex) {
            log.error("Failed to parse Monobank webhook payload", ex);
            return ResponseEntity.badRequest().build();
        } catch (Exception ex) {
            log.error("Failed to process Monobank webhook", ex);
            return ResponseEntity.internalServerError().build();
        }
    }
}
