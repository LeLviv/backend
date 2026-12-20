// ParkingOrderRepository.java
package ua.garage.lelviv.parking.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.garage.lelviv.parking.entity.ParkingOrder;

public interface ParkingOrderRepository extends JpaRepository<ParkingOrder, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM ParkingOrder o WHERE o.id = :id")
    Optional<ParkingOrder> findByIdForUpdate(@Param("id") UUID id);
}
