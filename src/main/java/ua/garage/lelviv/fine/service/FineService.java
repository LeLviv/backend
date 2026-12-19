package ua.garage.lelviv.fine.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ua.garage.lelviv.fine.dto.CreateFineRequest;
import ua.garage.lelviv.fine.dto.FinePaymentResponse;
import ua.garage.lelviv.fine.dto.FineResponse;
import ua.garage.lelviv.fine.entity.Fine;
import ua.garage.lelviv.fine.entity.FineStatus;
import ua.garage.lelviv.fine.entity.FineType;
import ua.garage.lelviv.fine.repository.FineRepository;
import ua.garage.lelviv.fine.util.FineNumberNormalizer;
import ua.garage.lelviv.payment.dto.PaymentFacade;
import ua.garage.lelviv.payment.dto.PaymentInitResult;
import ua.garage.lelviv.payment.dto.PaymentReferenceType;
import ua.garage.lelviv.payment.dto.request.CreatePaymentRequest;
import ua.garage.lelviv.vehicle.service.UserVehicleService;
import ua.garage.lelviv.vehicle.util.LicensePlateNormalizer;

@Service
@RequiredArgsConstructor
public class FineService {

    private static final long EARLY_DISCOUNT_DAYS = 10;
    private static final long DEFAULT_DUE_DAYS = 30;

    private final FineRepository fineRepository;
    private final UserVehicleService vehicleService;
    private final PaymentFacade paymentFacade;

    @Transactional(readOnly = true)
    public List<FineResponse> getMyFines(Long userId, FineStatus status, FineType fineType, String licensePlateFilter) {
        List<String> userPlates = vehicleService.getUserLicensePlates(userId);
        if (userPlates.isEmpty()) {
            return List.of();
        }

        List<String> targetPlates = userPlates;
        if (licensePlateFilter != null && !licensePlateFilter.isBlank()) {
            String normalizedFilter = normalizePlateOrThrow(licensePlateFilter);
            if (!userPlates.contains(normalizedFilter)) {
                return List.of();
            }
            targetPlates = List.of(normalizedFilter);
        }

        List<String> finalPlates = targetPlates;
        Specification<Fine> spec = (root, query, cb) -> root.get("licensePlate").in(finalPlates);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (fineType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("fineType"), fineType));
        }

        Instant now = Instant.now();
        return fineRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "issuedAt")).stream()
                .map(fine -> toResponse(fine, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public FineResponse lookupByNumber(String rawFineNumber) {
        String normalizedNumber = normalizeFineNumberOrThrow(rawFineNumber);
        Fine fine = fineRepository
                .findByFineNumber(normalizedNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fine not found"));

        return toResponse(fine, Instant.now());
    }

    @Transactional(readOnly = true)
    public FineResponse getFineById(UUID fineId) {
        Fine fine = fineRepository
                .findById(fineId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fine not found"));

        return toResponse(fine, Instant.now());
    }

    public FinePaymentResponse payFine(UUID fineId, Long userId) {
        Fine fine = fineRepository
                .findById(fineId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fine not found"));

        if (fine.getStatus() != FineStatus.UNPAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Fine is already paid or cancelled");
        }

        Instant now = Instant.now();
        boolean discountApplied = fine.isDiscountActive(now);
        long payableAmount = fine.calculateAmountKopiyok(now);

        String description = buildPaymentDescription(fine, discountApplied);
        CreatePaymentRequest paymentRequest = new CreatePaymentRequest(
                userId, payableAmount, PaymentReferenceType.FINE, fine.getId().toString(), description);

        PaymentInitResult initResult = paymentFacade.initiatePayment(paymentRequest);
        return new FinePaymentResponse(
                initResult.paymentId(), initResult.checkoutUrl(), payableAmount, discountApplied);
    }

    @Transactional
    public FineResponse createFine(CreateFineRequest request) {
        String normalizedNumber = normalizeFineNumberOrThrow(request.fineNumber());
        if (fineRepository.existsByFineNumber(normalizedNumber)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Fine with this number already exists");
        }

        String normalizedPlate = null;
        if (request.licensePlate() != null && !request.licensePlate().isBlank()) {
            normalizedPlate = normalizePlateOrThrow(request.licensePlate());
        } else if (request.fineType().requiresLicensePlate()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "License plate is required for " + request.fineType());
        }

        Instant issuedAt = request.issuedAt() != null ? request.issuedAt() : Instant.now();
        boolean discountEnabled = !Boolean.FALSE.equals(request.earlyDiscountEnabled());
        Instant discountUntil = discountEnabled ? issuedAt.plus(EARLY_DISCOUNT_DAYS, ChronoUnit.DAYS) : null;
        Instant dueDate =
                request.dueDate() != null ? request.dueDate() : issuedAt.plus(DEFAULT_DUE_DAYS, ChronoUnit.DAYS);

        Fine fine = Fine.builder()
                .fineNumber(normalizedNumber)
                .fineType(request.fineType())
                .licensePlate(normalizedPlate)
                .amountKopiyok(request.amountKopiyok())
                .violationTitle(request.violationTitle().trim())
                .violationDetails(trimToNull(request.violationDetails()))
                .articleCode(trimToNull(request.articleCode()))
                .location(trimToNull(request.location()))
                .issuedAt(issuedAt)
                .discountUntil(discountUntil)
                .dueDate(dueDate)
                .build();

        try {
            Fine saved = fineRepository.saveAndFlush(fine);
            return toResponse(saved, Instant.now());
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Fine with this number already exists", ex);
        }
    }

    @Transactional
    public void cancelFine(UUID fineId) {
        Fine fine = fineRepository
                .findByIdForUpdate(fineId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fine not found"));

        if (fine.getStatus() == FineStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot cancel an already paid fine");
        }
        if (fine.getStatus() == FineStatus.CANCELLED) {
            return;
        }

        fine.setStatus(FineStatus.CANCELLED);
        fineRepository.save(fine);
    }

    private String buildPaymentDescription(Fine fine, boolean discountApplied) {
        String base = "Оплата штрафу №" + fine.getFineNumber();
        if (fine.getLicensePlate() != null) {
            base += " (" + fine.getLicensePlate() + ")";
        }
        if (discountApplied) {
            base += " зі знижкою 50%";
        }
        return base.length() > 255 ? base.substring(0, 255) : base;
    }

    private String normalizeFineNumberOrThrow(String raw) {
        try {
            return FineNumberNormalizer.normalize(raw);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    private String normalizePlateOrThrow(String raw) {
        try {
            return LicensePlateNormalizer.normalize(raw);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    private String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private FineResponse toResponse(Fine fine, Instant now) {
        return new FineResponse(
                fine.getId(),
                fine.getFineNumber(),
                fine.getFineType(),
                fine.getLicensePlate(),
                fine.getStatus(),
                fine.getAmountKopiyok(),
                fine.calculateAmountKopiyok(now),
                fine.isDiscountActive(now),
                fine.getDiscountUntil(),
                fine.getViolationTitle(),
                fine.getViolationDetails(),
                fine.getArticleCode(),
                fine.getLocation(),
                fine.getIssuedAt(),
                fine.getDueDate(),
                fine.getPaidAt());
    }
}
