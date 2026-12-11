package ua.garage.lelviv.payment.service;

import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.garage.lelviv.payment.dto.PaymentStatus;
import ua.garage.lelviv.payment.dto.PaymentStatusChangedEvent;
import ua.garage.lelviv.payment.entity.Payment;
import ua.garage.lelviv.payment.gateway.MonobankDto;
import ua.garage.lelviv.payment.gateway.MonobankGateway;
import ua.garage.lelviv.payment.internal.PaymentStateMachine;
import ua.garage.lelviv.payment.repository.PaymentRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookProcessingService {

    private final PaymentRepository paymentRepository;
    private final PaymentStateMachine stateMachine;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void processMonobankWebhook(MonobankDto.WebhookPayload payload) {
        if (payload.invoiceId() == null || payload.status() == null) {
            log.warn("Ignoring malformed Monobank webhook: {}", payload);
            return;
        }

        Optional<Payment> optionalPayment = paymentRepository.findByExternalInvoiceIdForUpdate(payload.invoiceId());
        if (optionalPayment.isEmpty()) {
            optionalPayment = findByReferenceFallback(payload);
        }
        if (optionalPayment.isEmpty()) {
            log.warn("Received webhook for unknown invoiceId={}", payload.invoiceId());
            return;
        }

        Payment payment = optionalPayment.get();

        if (payment.getExternalInvoiceId() != null
                && !payment.getExternalInvoiceId().equals(payload.invoiceId())) {
            log.warn("Invoice mismatch for paymentId={}", payment.getId());
            return;
        }
        if (payload.amount() != null && !payload.amount().equals(payment.getAmountKopiyok())) {
            log.warn("Amount mismatch for paymentId={}", payment.getId());
            return;
        }
        if (payload.ccy() != null && !payload.ccy().equals(payment.getCurrency())) {
            log.warn("Currency mismatch for paymentId={}", payment.getId());
            return;
        }
        if (payment.getExternalInvoiceId() == null) {
            payment.setExternalInvoiceId(payload.invoiceId());
        }

        if (payload.modifiedDate() != null
                && payment.getLastWebhookModifiedAt() != null
                && payload.modifiedDate().isBefore(payment.getLastWebhookModifiedAt())) {
            log.info(
                    "Ignoring stale webhook for paymentId={}, webhookDate={}, lastSavedDate={}",
                    payment.getId(),
                    payload.modifiedDate(),
                    payment.getLastWebhookModifiedAt());
            return;
        }

        PaymentStatus nextStatus = MonobankGateway.mapStatus(payload.status());

        if (payment.getStatus() == nextStatus) {
            log.debug("Duplicate webhook status={} for paymentId={}", nextStatus, payment.getId());
            return;
        }

        if (!stateMachine.canTransition(payment.getStatus(), nextStatus)) {
            log.warn(
                    "Rejected invalid transition {} -> {} for paymentId={}",
                    payment.getStatus(),
                    nextStatus,
                    payment.getId());
            return;
        }

        payment.setStatus(nextStatus);
        if (payload.modifiedDate() != null) {
            payment.setLastWebhookModifiedAt(payload.modifiedDate());
        }

        paymentRepository.save(payment);
        log.info(
                "Payment {} transitioned to {} (ref={}:{})",
                payment.getId(),
                nextStatus,
                payment.getReferenceType(),
                payment.getReferenceId());

        eventPublisher.publishEvent(new PaymentStatusChangedEvent(
                payment.getId(), payment.getReferenceType(), payment.getReferenceId(), nextStatus));
    }

    private Optional<Payment> findByReferenceFallback(MonobankDto.WebhookPayload payload) {
        if (payload.reference() == null || payload.reference().isBlank()) {
            return Optional.empty();
        }
        try {
            return paymentRepository.findByIdForUpdate(UUID.fromString(payload.reference()));
        } catch (IllegalArgumentException ex) {
            log.warn("Invalid UUID in webhook reference={}", payload.reference());
            return Optional.empty();
        }
    }
}
