package ua.garage.lelviv.vehicle.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ua.garage.lelviv.vehicle.entity.UserVehicle;

public interface UserVehicleRepository extends JpaRepository<UserVehicle, UUID> {

    List<UserVehicle> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    Long countByUserId(Long userId);

    boolean existsByUserIdAndLicensePlate(Long userId, String licensePlate);

    Optional<UserVehicle> findByIdAndUserId(UUID id, Long userId);
}
