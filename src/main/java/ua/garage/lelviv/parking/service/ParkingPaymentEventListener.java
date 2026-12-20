package ua.garage.lelviv.parking.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.parking.entity.*;
import ua.garage.lelviv.parking.repository.ParkingOrderRepository;
import ua.garage.lelviv.parking.repository.ParkingSessionRepository;
import ua.garage.lelviv.payment.dto.PaymentReferenceType;
import ua.garage.lelviv.payment.dto.PaymentStatusChangedEvent;

@Slf4j
@Component
@RequiredArgsConstructor
public class ParkingPaymentEventListener {

    private final ParkingOrderRepository parkingOrderRepository;
    private final ParkingSessionRepository parkingSessionRepository;

    @EventListener
    public void onPaymentStatusChanged(PaymentStatusChangedEvent event) {
        if (event.referenceType() != PaymentReferenceType.PARKING) {
            return;
        }

        UUID orderId;
        try {
            orderId = UUID.fromString(event.referenceId());
        } catch (IllegalArgumentException ex) {
            log.error("Invalid parking order UUID in payment event: {}", event.referenceId(), ex);
            return;
        }

        switch (event.status()) {
            case SUCCESS -> handleSuccess(orderId, event.paymentId());
            case FAILURE, EXPIRED -> handleFailure(orderId, event.paymentId());
            case REVERSED -> handleReversed(orderId, event.paymentId());
            default -> {}
        }
    }

    private void handleSuccess(UUID orderId, UUID paymentId) {
        Optional<ParkingOrder> optionalOrder = parkingOrderRepository.findByIdForUpdate(orderId);
        if (optionalOrder.isEmpty()) {
            log.error("Received SUCCESS payment {} for non-existent parking order {}", paymentId, orderId);
            return;
        }

        ParkingOrder order = optionalOrder.get();
        if (order.getStatus() == ParkingOrderStatus.PAID) {
            log.warn("Parking order {} is already PAID (incoming payment={})", orderId, paymentId);
            return;
        }

        ParkingSession session =
                parkingSessionRepository.findByIdForUpdate(order.getSessionId()).orElse(null);
        if (session == null) {
            log.error("Parking session {} not found for order {}", order.getSessionId(), orderId);
            return;
        }

        Instant now = Instant.now();
        order.setStatus(ParkingOrderStatus.PAID);
        order.setPaymentId(paymentId);
        order.setPaidAt(now);
        parkingOrderRepository.save(order);

        if (order.getOrderType() == ParkingOrderType.INITIAL) {
            session.setStatus(ParkingSessionStatus.ACTIVE);
            session.setStartTime(now);
            session.setEndTime(now.plus(order.getDurationMinutes(), ChronoUnit.MINUTES));
            session.setTotalPaidKopiyok(order.getAmountKopiyok());
        } else {
            Instant baseEndTime =
                    (session.getEndTime() != null && session.getEndTime().isAfter(now)) ? session.getEndTime() : now;
            session.setEndTime(baseEndTime.plus(order.getDurationMinutes(), ChronoUnit.MINUTES));
            session.setTotalPaidKopiyok(session.getTotalPaidKopiyok() + order.getAmountKopiyok());
            session.setStatus(ParkingSessionStatus.ACTIVE);
        }

        parkingSessionRepository.save(session);
        log.info(
                "Applied {} parking order {} (+{} min) to session {}, active until {}",
                order.getOrderType(),
                orderId,
                order.getDurationMinutes(),
                session.getId(),
                session.getEndTime());
    }

    private void handleFailure(UUID orderId, UUID paymentId) {
        Optional<ParkingOrder> optionalOrder = parkingOrderRepository.findByIdForUpdate(orderId);
        if (optionalOrder.isEmpty()) {
            return;
        }

        ParkingOrder order = optionalOrder.get();
        if (order.getStatus() != ParkingOrderStatus.PENDING) {
            return;
        }

        order.setStatus(ParkingOrderStatus.FAILED);
        order.setPaymentId(paymentId);
        parkingOrderRepository.save(order);

        if (order.getOrderType() == ParkingOrderType.INITIAL) {
            parkingSessionRepository.findByIdForUpdate(order.getSessionId()).ifPresent(session -> {
                if (session.getStatus() == ParkingSessionStatus.PENDING) {
                    session.setStatus(ParkingSessionStatus.CANCELLED);
                    parkingSessionRepository.save(session);
                }
            });
        }
        log.info("Marked parking order {} as FAILED (payment={})", orderId, paymentId);
    }

    private void handleReversed(UUID orderId, UUID paymentId) {
        Optional<ParkingOrder> optionalOrder = parkingOrderRepository.findByIdForUpdate(orderId);
        if (optionalOrder.isEmpty()) {
            return;
        }

        ParkingOrder order = optionalOrder.get();
        if (order.getStatus() != ParkingOrderStatus.PAID || !paymentId.equals(order.getPaymentId())) {
            return;
        }

        order.setStatus(ParkingOrderStatus.REVERSED);
        parkingOrderRepository.save(order);

        parkingSessionRepository.findByIdForUpdate(order.getSessionId()).ifPresent(session -> {
            Instant now = Instant.now();
            session.setTotalPaidKopiyok(Math.max(0L, session.getTotalPaidKopiyok() - order.getAmountKopiyok()));
            if (order.getOrderType() == ParkingOrderType.INITIAL) {
                session.setStatus(ParkingSessionStatus.CANCELLED);
                session.setEndTime(now);
            } else if (session.getEndTime() != null) {
                Instant revertedEnd = session.getEndTime().minus(order.getDurationMinutes(), ChronoUnit.MINUTES);
                session.setEndTime(revertedEnd);
                if (!revertedEnd.isAfter(now)) {
                    session.setStatus(ParkingSessionStatus.EXPIRED);
                }
            }
            parkingSessionRepository.save(session);
        });
        log.info("Reversed parking order {} due to reversed payment {}", orderId, paymentId);
    }
}
