package ua.garage.lelviv.bus_routes.provider;

import com.google.transit.realtime.GtfsRealtime.FeedMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;
import ua.garage.lelviv.bus_routes.exception.VehicleProviderException;
import ua.garage.lelviv.bus_routes.mapper.VehicleFeedMapper;

@RequiredArgsConstructor
public class OpenVehicleProvider implements VehicleProvider {

    @Qualifier("openVehicleRestClient")
    private final RestClient openVehicleClient;

    private final VehicleFeedMapper mapper;

    public VehicleFeedDto fetchTransport() {
        FeedMessage response = openVehicleClient.get().retrieve().body(FeedMessage.class);

        if (response == null) {
            throw new VehicleProviderException("Vehicle Provider response is empty");
        }

        return mapper.toDto(response);
    }
}
