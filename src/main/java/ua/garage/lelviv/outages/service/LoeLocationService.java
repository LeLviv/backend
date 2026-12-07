package ua.garage.lelviv.outages.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.outages.client.LoePowerApiClient;
import ua.garage.lelviv.outages.config.LoeOutagesConfig;
import ua.garage.lelviv.outages.dto.location.BuildingGroupDto;
import ua.garage.lelviv.outages.dto.location.CityDto;
import ua.garage.lelviv.outages.dto.location.StreetDto;

@Service
@RequiredArgsConstructor
@CacheConfig(cacheManager = "outagesLocationsCacheManager")
public class LoeLocationService {

    private final LoePowerApiClient powerApiClient;

    @Cacheable(value = LoeOutagesConfig.CITIES_CACHE, key = "'all'", sync = true)
    public List<CityDto> getCities() {
        return powerApiClient.fetchCities().stream()
                .map(c ->
                        new CityDto(c.id(), c.name(), c.otg() != null ? c.otg().name() : null))
                .toList();
    }

    @Cacheable(value = LoeOutagesConfig.STREETS_CACHE, key = "#cityId", sync = true)
    public List<StreetDto> getStreets(long cityId) {
        return powerApiClient.fetchStreets(cityId).stream()
                .map(s -> new StreetDto(s.id(), s.name()))
                .toList();
    }

    @Cacheable(value = LoeOutagesConfig.BUILDINGS_CACHE, key = "#cityId + '_' + #streetId", sync = true)
    public List<BuildingGroupDto> getBuildingsWithGroups(long cityId, long streetId) {
        Map<String, BuildingGroupDto> uniqueBuildings = new LinkedHashMap<>();
        for (LoePowerApiClient.PwAccountResponse acc : powerApiClient.fetchAccounts(cityId, streetId)) {
            String buildingName = normalize(acc.buildingName());
            String group = normalize(acc.chergGpv());
            if (buildingName != null && group != null) {
                uniqueBuildings.putIfAbsent(buildingName, new BuildingGroupDto(buildingName, group));
            }
        }
        return List.copyOf(uniqueBuildings.values());
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
