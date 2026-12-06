package ua.garage.lelviv.payment.dto;

import ua.garage.lelviv.payment.dto.request.CreatePaymentRequest;

public interface PaymentFacade {
    PaymentInitResult initiatePayment(CreatePaymentRequest request);
}
