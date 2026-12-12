package ua.garage.lelviv.bus_routes.provider;

import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;

public interface VehicleProvider {

    VehicleFeedDto fetchTransport();
}
