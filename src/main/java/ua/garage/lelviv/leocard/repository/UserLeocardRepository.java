package ua.garage.lelviv.leocard.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.garage.lelviv.leocard.entity.UserLeocard;

public interface UserLeocardRepository extends JpaRepository<UserLeocard, UUID> {

    List<UserLeocard> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserId(Long userId);

    boolean existsByUserIdAndCardNumber(Long userId, String cardNumber);

    Optional<UserLeocard> findByIdAndUserId(UUID id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM UserLeocard c WHERE c.id = :id")
    Optional<UserLeocard> findByIdForUpdate(@Param("id") UUID id);
}
