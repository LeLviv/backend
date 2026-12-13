package ua.garage.lelviv.bus_routes.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.bus_routes.mapper.VehicleFeedMapper;
import ua.garage.lelviv.bus_routes.provider.OpenVehicleProvider;
import ua.garage.lelviv.bus_routes.provider.VehicleProvider;

@Configuration
public class VehicleProviderConfig {

    @Bean
    VehicleProvider vehicleProvider(
            @Qualifier("openVehicleRestClient") RestClient restClient, VehicleFeedMapper vehicleFeedMapper) {
        return new OpenVehicleProvider(restClient, vehicleFeedMapper);
    }
}
