package ua.garage.lelviv.parking.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import ua.garage.lelviv.parking.dto.*;
import ua.garage.lelviv.parking.entity.*;
import ua.garage.lelviv.parking.repository.ParkingLotRepository;
import ua.garage.lelviv.parking.repository.ParkingOrderRepository;
import ua.garage.lelviv.parking.repository.ParkingSessionRepository;
import ua.garage.lelviv.payment.dto.PaymentFacade;
import ua.garage.lelviv.payment.dto.PaymentInitResult;
import ua.garage.lelviv.payment.dto.PaymentReferenceType;
import ua.garage.lelviv.payment.dto.request.CreatePaymentRequest;
import ua.garage.lelviv.vehicle.entity.UserVehicle;
import ua.garage.lelviv.vehicle.repository.UserVehicleRepository;

@Service
@RequiredArgsConstructor
public class ParkingService {

    private final ParkingLotRepository parkingLotRepository;
    private final ParkingSessionRepository parkingSessionRepository;
    private final ParkingOrderRepository parkingOrderRepository;
    private final UserVehicleRepository userVehicleRepository;
    private final PaymentFacade paymentFacade;
    private final TransactionTemplate transactionTemplate;

    @Transactional(readOnly = true)
    public List<ParkingLotResponse> getParkingLots(String search) {
        List<ParkingLot> lots = (search == null || search.isBlank())
                ? parkingLotRepository.findAllByOrderByDisplayNameAsc()
                : parkingLotRepository.findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(search.trim());

        return lots.stream().map(this::toLotResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ParkingSessionResponse> getActiveSessions(Long userId, UUID vehicleId) {
        Instant now = Instant.now();
        if (vehicleId != null) {
            return parkingSessionRepository
                    .findActiveByUserIdAndVehicleId(userId, vehicleId, now)
                    .map(s -> List.of(toSessionResponse(s, now)))
                    .orElseGet(List::of);
        }
        return parkingSessionRepository.findAllActiveByUserId(userId, now).stream()
                .map(s -> toSessionResponse(s, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ParkingSessionResponse> getSessionHistory(Long userId) {
        Instant now = Instant.now();
        return parkingSessionRepository.findHistoryByUserId(userId).stream()
                .map(s -> toSessionResponse(s, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public ParkingSessionResponse getSession(UUID sessionId, Long userId) {
        ParkingSession session = parkingSessionRepository
                .findByIdAndUserIdWithLot(sessionId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parking session not found"));
        return toSessionResponse(session, Instant.now());
    }

    public ParkingPaymentResponse startParking(Long userId, StartParkingRequest request) {
        PreparedOrder prepared = transactionTemplate.execute(status -> {
            UserVehicle vehicle = userVehicleRepository
                    .findByIdAndUserId(request.vehicleId(), userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));

            if (parkingSessionRepository.existsByVehicleIdAndStatusAndEndTimeAfter(
                    vehicle.getId(), ParkingSessionStatus.ACTIVE, Instant.now())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle already has an active parking session");
            }

            ParkingLot lot = parkingLotRepository
                    .findById(request.parkingLotId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parking lot not found"));

            long amountKopiyok = calculateAmountKopiyok(lot.getHourlyRateKopiykas(), request.durationMinutes());

            ParkingSession session = parkingSessionRepository.save(ParkingSession.builder()
                    .userId(userId)
                    .vehicleId(vehicle.getId())
                    .licensePlate(vehicle.getLicensePlate())
                    .vehicleLabel(vehicle.getLabel())
                    .parkingLot(lot)
                    .status(ParkingSessionStatus.PENDING)
                    .totalPaidKopiyok(0L)
                    .build());

            ParkingOrder order = parkingOrderRepository.save(ParkingOrder.builder()
                    .sessionId(session.getId())
                    .userId(userId)
                    .orderType(ParkingOrderType.INITIAL)
                    .durationMinutes(request.durationMinutes())
                    .amountKopiyok(amountKopiyok)
                    .status(ParkingOrderStatus.PENDING)
                    .build());

            String description = buildDescription(
                    "Паркування", lot.getDisplayName(), vehicle.getLicensePlate(), request.durationMinutes());

            return new PreparedOrder(
                    session.getId(), order.getId(), amountKopiyok, request.durationMinutes(), description);
        });

        return initiateOrderPayment(userId, prepared, true);
    }

    public ParkingPaymentResponse extendParking(UUID sessionId, Long userId, ExtendParkingRequest request) {
        PreparedOrder prepared = transactionTemplate.execute(status -> {
            ParkingSession session = parkingSessionRepository
                    .findByIdAndUserIdWithLot(sessionId, userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parking session not found"));

            if (!session.isEffectivelyActive(Instant.now())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Only active parking sessions can be extended");
            }

            ParkingLot lot = session.getParkingLot();
            long amountKopiyok = calculateAmountKopiyok(lot.getHourlyRateKopiykas(), request.additionalMinutes());

            ParkingOrder order = parkingOrderRepository.save(ParkingOrder.builder()
                    .sessionId(session.getId())
                    .userId(userId)
                    .orderType(ParkingOrderType.EXTENSION)
                    .durationMinutes(request.additionalMinutes())
                    .amountKopiyok(amountKopiyok)
                    .status(ParkingOrderStatus.PENDING)
                    .build());

            String description = buildDescription(
                    "Продовження паркування",
                    lot.getDisplayName(),
                    session.getLicensePlate(),
                    request.additionalMinutes());

            return new PreparedOrder(
                    session.getId(), order.getId(), amountKopiyok, request.additionalMinutes(), description);
        });

        return initiateOrderPayment(userId, prepared, false);
    }

    private ParkingPaymentResponse initiateOrderPayment(
            Long userId, PreparedOrder prepared, boolean cancelSessionOnFail) {
        PaymentInitResult initResult;
        try {
            initResult = paymentFacade.initiatePayment(new CreatePaymentRequest(
                    userId,
                    prepared.amountKopiyok(),
                    PaymentReferenceType.PARKING,
                    prepared.orderId().toString(),
                    prepared.description()));
        } catch (Exception ex) {
            markOrderInitFailed(prepared.orderId(), prepared.sessionId(), cancelSessionOnFail);
            throw ex;
        }

        transactionTemplate.executeWithoutResult(status -> parkingOrderRepository
                .findByIdForUpdate(prepared.orderId())
                .ifPresent(order -> {
                    if (order.getPaymentId() == null) {
                        order.setPaymentId(initResult.paymentId());
                    }
                }));

        return new ParkingPaymentResponse(
                prepared.sessionId(),
                prepared.orderId(),
                initResult.paymentId(),
                initResult.checkoutUrl(),
                prepared.amountKopiyok(),
                prepared.durationMinutes());
    }

    private void markOrderInitFailed(UUID orderId, UUID sessionId, boolean cancelSession) {
        transactionTemplate.executeWithoutResult(status -> {
            parkingOrderRepository.findByIdForUpdate(orderId).ifPresent(order -> {
                if (order.getStatus() == ParkingOrderStatus.PENDING) {
                    order.setStatus(ParkingOrderStatus.FAILED);
                }
            });
            if (cancelSession) {
                parkingSessionRepository.findByIdForUpdate(sessionId).ifPresent(session -> {
                    if (session.getStatus() == ParkingSessionStatus.PENDING) {
                        session.setStatus(ParkingSessionStatus.CANCELLED);
                    }
                });
            }
        });
    }

    private long calculateAmountKopiyok(long hourlyRateKopiykas, int durationMinutes) {
        return BigDecimal.valueOf(hourlyRateKopiykas)
                .multiply(BigDecimal.valueOf(durationMinutes))
                .divide(BigDecimal.valueOf(60), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    private String buildDescription(String prefix, String lotName, String plate, int minutes) {
        String text = prefix + ": " + lotName + " (" + plate + ", " + minutes + " хв)";
        return text.length() > 255 ? text.substring(0, 255) : text;
    }

    private ParkingLotResponse toLotResponse(ParkingLot lot) {
        return new ParkingLotResponse(
                lot.getId(),
                lot.getDisplayName(),
                lot.getStreet(),
                lot.getLocator(),
                lot.getZone(),
                lot.getHourlyRateKopiykas(),
                lot.getOpeningHours(),
                lot.getLat(),
                lot.getLon());
    }

    private ParkingSessionResponse toSessionResponse(ParkingSession session, Instant now) {
        ParkingSessionStatus effectiveStatus = (session.getStatus() == ParkingSessionStatus.ACTIVE
                        && session.getEndTime() != null
                        && !session.getEndTime().isAfter(now))
                ? ParkingSessionStatus.EXPIRED
                : session.getStatus();

        ParkingLot lot = session.getParkingLot();
        return new ParkingSessionResponse(
                session.getId(),
                session.getVehicleId(),
                session.getLicensePlate(),
                session.getVehicleLabel(),
                lot.getId(),
                lot.getDisplayName(),
                lot.getZone(),
                lot.getHourlyRateKopiykas(),
                effectiveStatus,
                session.getStartTime(),
                session.getEndTime(),
                session.getTotalPaidKopiyok());
    }

    private record PreparedOrder(
            UUID sessionId, UUID orderId, long amountKopiyok, int durationMinutes, String description) {}
}
