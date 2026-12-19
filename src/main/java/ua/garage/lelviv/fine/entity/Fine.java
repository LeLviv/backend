package ua.garage.lelviv.fine.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@Entity
@Table(name = "fines")
public class Fine {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "fine_number", nullable = false, unique = true, length = 64)
    private String fineNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "fine_type", nullable = false, length = 32)
    private FineType fineType;

    @Column(name = "license_plate", length = 16)
    private String licensePlate;

    @Column(name = "amount_kopiyok", nullable = false)
    private Long amountKopiyok;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FineStatus status = FineStatus.UNPAID;

    @Column(name = "violation_title", nullable = false, length = 255)
    private String violationTitle;

    @Column(name = "violation_details", columnDefinition = "TEXT")
    private String violationDetails;

    @Column(name = "article_code", length = 64)
    private String articleCode;

    @Column(length = 255)
    private String location;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "discount_until")
    private Instant discountUntil;

    @Column(name = "due_date")
    private Instant dueDate;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Version
    @Column(nullable = false)
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public boolean isDiscountActive(Instant now) {
        return status == FineStatus.UNPAID && discountUntil != null && !now.isAfter(discountUntil);
    }

    public Long calculateAmountKopiyok(Instant now) {
        if (status != FineStatus.UNPAID) {
            return 0L;
        }
        if (isDiscountActive(now)) {
            return Math.max(1L, amountKopiyok / 2);
        }
        return amountKopiyok;
    }
}
