package ua.garage.lelviv.fine.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.fine.entity.Fine;
import ua.garage.lelviv.fine.entity.FineStatus;
import ua.garage.lelviv.fine.repository.FineRepository;
import ua.garage.lelviv.payment.dto.PaymentReferenceType;
import ua.garage.lelviv.payment.dto.PaymentStatus;
import ua.garage.lelviv.payment.dto.PaymentStatusChangedEvent;

@Slf4j
@Component
@RequiredArgsConstructor
public class FinePaymentEventListener {

    private final FineRepository fineRepository;

    @EventListener
    public void onPaymentStatusChanged(PaymentStatusChangedEvent event) {
        if (event.referenceType() != PaymentReferenceType.FINE) {
            return;
        }

        UUID fineId;
        try {
            fineId = UUID.fromString(event.referenceId());
        } catch (IllegalArgumentException ex) {
            log.error("Invalid fine UUID in payment event: {}", event.referenceId(), ex);
            return;
        }

        if (event.status() == PaymentStatus.SUCCESS) {
            handlePaymentSuccess(fineId, event.paymentId());
        } else if (event.status() == PaymentStatus.REVERSED) {
            handlePaymentReversed(fineId, event.paymentId());
        }
    }

    private void handlePaymentSuccess(UUID fineId, UUID paymentId) {
        Optional<Fine> optionalFine = fineRepository.findByIdForUpdate(fineId);
        if (optionalFine.isEmpty()) {
            log.error("Received SUCCESS payment {} for non-existent fine {}", paymentId, fineId);
            return;
        }

        Fine fine = optionalFine.get();
        if (fine.getStatus() == FineStatus.PAID) {
            log.warn(
                    "Fine {} is already PAID (existingPayment={}, incomingPayment={})",
                    fineId,
                    fine.getPaymentId(),
                    paymentId);
            return;
        }
        if (fine.getStatus() == FineStatus.CANCELLED) {
            log.warn(
                    "Fine {} was CANCELLED before payment {} succeeded — manual refund may be required",
                    fineId,
                    paymentId);
            return;
        }

        fine.setStatus(FineStatus.PAID);
        fine.setPaidAt(Instant.now());
        fine.setPaymentId(paymentId);
        fineRepository.save(fine);

        log.info("Marked fine {} as PAID via payment {}", fineId, paymentId);
    }

    private void handlePaymentReversed(UUID fineId, UUID paymentId) {
        Optional<Fine> optionalFine = fineRepository.findByIdForUpdate(fineId);
        if (optionalFine.isEmpty()) {
            return;
        }

        Fine fine = optionalFine.get();
        if (fine.getStatus() == FineStatus.PAID && paymentId.equals(fine.getPaymentId())) {
            fine.setStatus(FineStatus.UNPAID);
            fine.setPaidAt(null);
            fine.setPaymentId(null);
            fineRepository.save(fine);
            log.info("Reverted fine {} back to UNPAID due to reversed payment {}", fineId, paymentId);
        }
    }
}
