package ua.garage.lelviv.leocard.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.leocard.entity.LeocardTopup;
import ua.garage.lelviv.leocard.entity.TopupStatus;
import ua.garage.lelviv.leocard.repository.LeocardTopupRepository;
import ua.garage.lelviv.leocard.repository.UserLeocardRepository;
import ua.garage.lelviv.payment.dto.PaymentReferenceType;
import ua.garage.lelviv.payment.dto.PaymentStatusChangedEvent;

@Slf4j
@Component
@RequiredArgsConstructor
public class LeocardPaymentEventListener {

    private final LeocardTopupRepository topupRepository;
    private final UserLeocardRepository leocardRepository;

    @EventListener
    public void onPaymentStatusChanged(PaymentStatusChangedEvent event) {
        if (event.referenceType() != PaymentReferenceType.LEOCARD) {
            return;
        }

        UUID topupId;
        try {
            topupId = UUID.fromString(event.referenceId());
        } catch (IllegalArgumentException ex) {
            log.warn("Invalid LeoCard topup referenceId={}", event.referenceId());
            return;
        }

        LeocardTopup topup = topupRepository.findByIdForUpdate(topupId).orElse(null);
        if (topup == null) {
            log.warn("LeoCard topup not found for referenceId={}", topupId);
            return;
        }

        if (topup.getPaymentId() == null) {
            topup.setPaymentId(event.paymentId());
        }

        switch (event.status()) {
            case SUCCESS -> handleSuccess(topup);
            case FAILURE, EXPIRED -> {
                if (topup.getStatus() == TopupStatus.PENDING) {
                    topup.setStatus(TopupStatus.FAILED);
                }
            }
            case REVERSED -> handleReversed(topup);
            case PENDING, PROCESSING -> {}
        }
    }

    private void handleSuccess(LeocardTopup topup) {
        if (topup.getStatus() == TopupStatus.COMPLETED) {
            return;
        }

        topup.setStatus(TopupStatus.COMPLETED);

        if (topup.getLeocardId() != null) {
            leocardRepository
                    .findByIdForUpdate(topup.getLeocardId())
                    .ifPresent(card -> card.setBalanceKopiyok(card.getBalanceKopiyok() + topup.getAmountKopiyok()));
        }

        log.info("Completed LeoCard topup {} (+{} kopiyok)", topup.getId(), topup.getAmountKopiyok());
    }

    private void handleReversed(LeocardTopup topup) {
        if (topup.getStatus() != TopupStatus.COMPLETED) {
            return;
        }

        topup.setStatus(TopupStatus.REVERSED);

        if (topup.getLeocardId() != null) {
            leocardRepository
                    .findByIdForUpdate(topup.getLeocardId())
                    .ifPresent(card -> card.setBalanceKopiyok(
                            Math.max(0L, card.getBalanceKopiyok() - topup.getAmountKopiyok())));
        }

        log.info("Reversed LeoCard topup {}", topup.getId());
    }
}