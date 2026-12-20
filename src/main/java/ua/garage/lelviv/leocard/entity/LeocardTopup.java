package ua.garage.lelviv.leocard.entity;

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
@Table(name = "leocard_topups")
public class LeocardTopup {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "leocard_id")
    private UUID leocardId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "payment_id", unique = true)
    private UUID paymentId;

    @Column(name = "amount_kopiyok", nullable = false)
    private Long amountKopiyok;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TopupStatus status = TopupStatus.PENDING;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
