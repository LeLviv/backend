package ua.garage.lelviv.parking.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.garage.lelviv.parking.entity.ParkingSession;
import ua.garage.lelviv.parking.entity.ParkingSessionStatus;

public interface ParkingSessionRepository extends JpaRepository<ParkingSession, UUID> {

    boolean existsByVehicleIdAndStatusAndEndTimeAfter(UUID vehicleId, ParkingSessionStatus status, Instant now);

    @Query("""
            SELECT s FROM ParkingSession s
            JOIN FETCH s.parkingLot
            WHERE s.userId = :userId
              AND s.status = ua.garage.lelviv.parking.entity.ParkingSessionStatus.ACTIVE
              AND s.endTime > :now
            ORDER BY s.endTime ASC
            """)
    List<ParkingSession> findAllActiveByUserId(@Param("userId") Long userId, @Param("now") Instant now);

    @Query("""
            SELECT s FROM ParkingSession s
            JOIN FETCH s.parkingLot
            WHERE s.userId = :userId
              AND s.vehicleId = :vehicleId
              AND s.status = ua.garage.lelviv.parking.entity.ParkingSessionStatus.ACTIVE
              AND s.endTime > :now
            """)
    Optional<ParkingSession> findActiveByUserIdAndVehicleId(
            @Param("userId") Long userId, @Param("vehicleId") UUID vehicleId, @Param("now") Instant now);

    @Query("""
            SELECT s FROM ParkingSession s
            JOIN FETCH s.parkingLot
            WHERE s.id = :id AND s.userId = :userId
            """)
    Optional<ParkingSession> findByIdAndUserIdWithLot(@Param("id") UUID id, @Param("userId") Long userId);

    @Query("""
            SELECT s FROM ParkingSession s
            JOIN FETCH s.parkingLot
            WHERE s.userId = :userId
              AND s.status <> ua.garage.lelviv.parking.entity.ParkingSessionStatus.PENDING
            ORDER BY s.createdAt DESC
            """)
    List<ParkingSession> findHistoryByUserId(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ParkingSession s WHERE s.id = :id")
    Optional<ParkingSession> findByIdForUpdate(@Param("id") UUID id);

    @Modifying
    @Query("""
            UPDATE ParkingSession s
            SET s.status = ua.garage.lelviv.parking.entity.ParkingSessionStatus.EXPIRED,
                s.updatedAt = :now
            WHERE s.status = ua.garage.lelviv.parking.entity.ParkingSessionStatus.ACTIVE
              AND s.endTime <= :now
            """)
    int expireOverdueSessions(@Param("now") Instant now);
}
