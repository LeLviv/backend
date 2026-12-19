package ua.garage.lelviv.fine.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.garage.lelviv.fine.entity.Fine;

public interface FineRepository extends JpaRepository<Fine, UUID>, JpaSpecificationExecutor<Fine> {

    Optional<Fine> findByFineNumber(String fineNumber);

    boolean existsByFineNumber(String fineNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM Fine f WHERE f.id = :id")
    Optional<Fine> findByIdForUpdate(@Param("id") UUID id);
}
