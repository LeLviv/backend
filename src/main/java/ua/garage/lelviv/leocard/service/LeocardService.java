package ua.garage.lelviv.leocard.service;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import ua.garage.lelviv.leocard.dto.AddLeocardRequest;
import ua.garage.lelviv.leocard.dto.LeocardResponse;
import ua.garage.lelviv.leocard.dto.LeocardTopupResponse;
import ua.garage.lelviv.leocard.dto.TopupLeocardRequest;
import ua.garage.lelviv.leocard.entity.LeocardTopup;
import ua.garage.lelviv.leocard.entity.TopupStatus;
import ua.garage.lelviv.leocard.entity.UserLeocard;
import ua.garage.lelviv.leocard.repository.LeocardTopupRepository;
import ua.garage.lelviv.leocard.repository.UserLeocardRepository;
import ua.garage.lelviv.payment.dto.PaymentFacade;
import ua.garage.lelviv.payment.dto.PaymentInitResult;
import ua.garage.lelviv.payment.dto.PaymentReferenceType;
import ua.garage.lelviv.payment.dto.request.CreatePaymentRequest;

@Service
@RequiredArgsConstructor
public class LeocardService {

    private static final int MAX_CARDS_PER_USER = 5;
    private static final Pattern VALID_CARD_NUMBER = Pattern.compile("^\\d{8,19}$");

    private final UserLeocardRepository leocardRepository;
    private final LeocardTopupRepository topupRepository;
    private final PaymentFacade paymentFacade;
    private final TransactionTemplate transactionTemplate;

    @Transactional(readOnly = true)
    public List<LeocardResponse> getUserCards(Long userId) {
        return leocardRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public LeocardResponse addCard(Long userId, AddLeocardRequest request) {
        String cardNumber = cleanCardNumberOrThrow(request.cardNumber());

        if (leocardRepository.existsByUserIdAndCardNumber(userId, cardNumber)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "LeoCard with this number already exists");
        }

        if (leocardRepository.countByUserId(userId) >= MAX_CARDS_PER_USER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Maximum limit of " + MAX_CARDS_PER_USER + " LeoCards reached");
        }

        UserLeocard card = UserLeocard.builder()
                .userId(userId)
                .cardNumber(cardNumber)
                .label(normalizeLabel(request.label()))
                .build();

        try {
            UserLeocard saved = leocardRepository.saveAndFlush(card);
            return toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "LeoCard with this number already exists");
        }
    }

    @Transactional
    public void deleteCard(UUID cardId, Long userId) {
        UserLeocard card = leocardRepository
                .findByIdAndUserId(cardId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "LeoCard not found"));

        leocardRepository.delete(card);
    }

    public LeocardTopupResponse initiateTopup(UUID cardId, Long userId, TopupLeocardRequest request) {
        record PendingTopup(UUID topupId, String cardNumber) {}

        PendingTopup pending = transactionTemplate.execute(status -> {
            UserLeocard card = leocardRepository
                    .findByIdAndUserId(cardId, userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "LeoCard not found"));

            LeocardTopup topup = topupRepository.save(LeocardTopup.builder()
                    .leocardId(card.getId())
                    .userId(userId)
                    .amountKopiyok(request.amountKopiyok())
                    .build());

            return new PendingTopup(topup.getId(), card.getCardNumber());
        });

        PaymentInitResult paymentResult;
        try {
            paymentResult = paymentFacade.initiatePayment(new CreatePaymentRequest(
                    userId,
                    request.amountKopiyok(),
                    PaymentReferenceType.LEOCARD,
                    pending.topupId().toString(),
                    "Поповнення ЛеоКарт " + pending.cardNumber()));
        } catch (Exception ex) {
            transactionTemplate.executeWithoutResult(status -> topupRepository
                    .findByIdForUpdate(pending.topupId())
                    .ifPresent(managed -> {
                        if (managed.getStatus() == TopupStatus.PENDING) {
                            managed.setStatus(TopupStatus.FAILED);
                        }
                    }));
            throw ex;
        }

        transactionTemplate.executeWithoutResult(status -> topupRepository
                .findByIdForUpdate(pending.topupId())
                .ifPresent(managed -> {
                    if (managed.getPaymentId() == null) {
                        managed.setPaymentId(paymentResult.paymentId());
                    }
                }));

        return new LeocardTopupResponse(
                pending.topupId(), paymentResult.paymentId(), paymentResult.checkoutUrl(), request.amountKopiyok());
    }

    private String cleanCardNumberOrThrow(String raw) {
        String cleaned = raw.replaceAll("[\\s-]+", "");
        if (!VALID_CARD_NUMBER.matcher(cleaned).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Card number must contain 8 to 19 digits");
        }
        return cleaned;
    }

    private String normalizeLabel(String rawLabel) {
        if (rawLabel == null || rawLabel.isBlank()) {
            return null;
        }
        return rawLabel.trim();
    }

    private LeocardResponse toResponse(UserLeocard card) {
        return new LeocardResponse(
                card.getId(), card.getCardNumber(), card.getLabel(), card.getBalanceKopiyok(), card.getCreatedAt());
    }
}
