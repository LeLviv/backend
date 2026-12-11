package ua.garage.lelviv.payment.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import ua.garage.lelviv.payment.dto.PaymentFacade;
import ua.garage.lelviv.payment.dto.PaymentInitResult;
import ua.garage.lelviv.payment.dto.PaymentStatus;
import ua.garage.lelviv.payment.dto.PaymentStatusResponse;
import ua.garage.lelviv.payment.dto.request.CreatePaymentRequest;
import ua.garage.lelviv.payment.entity.Payment;
import ua.garage.lelviv.payment.gateway.GatewayInvoiceResult;
import ua.garage.lelviv.payment.gateway.PaymentGateway;
import ua.garage.lelviv.payment.repository.PaymentRepository;

@Service
@RequiredArgsConstructor
public class PaymentService implements PaymentFacade {
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final TransactionTemplate transactionTemplate;

    @Override
    public PaymentInitResult initiatePayment(CreatePaymentRequest request) {
        Payment payment = transactionTemplate.execute(status -> paymentRepository.save(Payment.builder()
                .userId(request.userId())
                .amountKopiyok(request.amountKopiyok())
                .referenceType(request.referenceType())
                .referenceId(request.referenceId())
                .description(request.description())
                .build()));

        GatewayInvoiceResult invoice;

        try {
            invoice =
                    paymentGateway.createInvoice(payment.getId(), payment.getAmountKopiyok(), payment.getDescription());
        } catch (Exception ex) {
            transactionTemplate.executeWithoutResult(status -> paymentRepository
                    .findByIdForUpdate(payment.getId())
                    .ifPresent(managed -> {
                        if (managed.getStatus() == PaymentStatus.PENDING) {
                            managed.setStatus(PaymentStatus.FAILURE);
                        }
                    }));
            throw ex;
        }

        transactionTemplate.executeWithoutResult(status -> {
            Payment managed =
                    paymentRepository.findByIdForUpdate(payment.getId()).orElseThrow();
            if (managed.getExternalInvoiceId() == null) {
                managed.setExternalInvoiceId(invoice.externalInvoiceId());
            }
            managed.setCheckoutUrl(invoice.checkoutUrl());
        });

        return new PaymentInitResult(payment.getId(), invoice.checkoutUrl());
    }

    @Transactional(readOnly = true)
    public PaymentStatusResponse getPaymentStatus(UUID paymentId, Long userId) {
        Payment payment = paymentRepository
                .findByIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        return new PaymentStatusResponse(
                payment.getId(),
                payment.getStatus(),
                payment.getAmountKopiyok(),
                payment.getReferenceType(),
                payment.getReferenceId());
    }
}
