package ua.garage.lelviv.leocard.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.garage.lelviv.leocard.entity.LeocardTopup;

public interface LeocardTopupRepository extends JpaRepository<LeocardTopup, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM LeocardTopup t WHERE t.id = :id")
    Optional<LeocardTopup> findByIdForUpdate(@Param("id") UUID id);
}
