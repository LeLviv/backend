package ua.garage.lelviv.bus_routes.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ua.garage.lelviv.bus_routes.entity.VehicleFeedDto;

@Configuration
public class VehicleCacheConfig {

    public static final String VEHICLES_CACHE_KEY = "all_vehicles";

    @Bean
    public Cache<String, List<VehicleFeedDto.VehiclePositionDto>> vehiclePositionsCache(
            VehicleProviderProperties properties) {
        return Caffeine.newBuilder()
                .expireAfterWrite(properties.cacheTtl())
                .maximumSize(1)
                .build();
    }
}
