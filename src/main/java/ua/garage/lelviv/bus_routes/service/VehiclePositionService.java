package ua.garage.lelviv.bus_routes.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;
import ua.garage.lelviv.bus_routes.provider.VehicleProvider;

@Service
@RequiredArgsConstructor
public class VehiclePositionService {

    private final VehicleProvider vehicleProvider;

    public VehicleFeedDto getAllVehicles() {
        return vehicleProvider.fetchTransport();
    }
}
