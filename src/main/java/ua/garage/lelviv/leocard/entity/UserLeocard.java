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
@Table(
        name = "user_leocards",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_user_leocards_user_number",
                        columnNames = {"user_id", "card_number"}))
public class UserLeocard {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "card_number", nullable = false, length = 32)
    private String cardNumber;

    @Column(length = 64)
    private String label;

    @Builder.Default
    @Column(name = "balance_kopiyok", nullable = false)
    private Long balanceKopiyok = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
