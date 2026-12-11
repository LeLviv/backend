package ua.garage.lelviv.payment.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.garage.lelviv.payment.dto.PaymentStatus;
import ua.garage.lelviv.payment.entity.Payment;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByIdAndUserId(UUID id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.externalInvoiceId = :invoiceId")
    Optional<Payment> findByExternalInvoiceIdForUpdate(@Param("invoiceId") String invoiceId);

    List<Payment> findAllByStatusInAndCreatedAtBefore(Collection<PaymentStatus> statuses, Instant threshold);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param(("id")) UUID id);
}
