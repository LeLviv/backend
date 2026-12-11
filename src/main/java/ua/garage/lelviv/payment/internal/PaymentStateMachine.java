package ua.garage.lelviv.payment.internal;

import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import ua.garage.lelviv.payment.dto.PaymentStatus;

@Component
public class PaymentStateMachine {
    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = Map.of(
            PaymentStatus.PENDING,
                    Set.of(
                            PaymentStatus.PROCESSING,
                            PaymentStatus.SUCCESS,
                            PaymentStatus.FAILURE,
                            PaymentStatus.EXPIRED),
            PaymentStatus.PROCESSING, Set.of(PaymentStatus.SUCCESS, PaymentStatus.FAILURE, PaymentStatus.EXPIRED),
            PaymentStatus.FAILURE, Set.of(PaymentStatus.PROCESSING, PaymentStatus.SUCCESS, PaymentStatus.EXPIRED),
            PaymentStatus.SUCCESS, Set.of(PaymentStatus.REVERSED),
            PaymentStatus.EXPIRED, Set.of());

    public boolean canTransition(PaymentStatus current, PaymentStatus next) {
        return ALLOWED.getOrDefault(current, Set.of()).contains(next);
    }
}
