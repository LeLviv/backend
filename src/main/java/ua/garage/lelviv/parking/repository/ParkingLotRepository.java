package ua.garage.lelviv.parking.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ua.garage.lelviv.parking.entity.ParkingLot;

public interface ParkingLotRepository extends JpaRepository<ParkingLot, Long> {

    List<ParkingLot> findAllByOrderByDisplayNameAsc();

    List<ParkingLot> findByDisplayNameContainingIgnoreCaseOrderByDisplayNameAsc(String search);
}
