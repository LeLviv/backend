package ua.garage.lelviv.outages.controller;

import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ua.garage.lelviv.outages.dto.location.BuildingGroupDto;
import ua.garage.lelviv.outages.dto.location.CityDto;
import ua.garage.lelviv.outages.dto.location.StreetDto;
import ua.garage.lelviv.outages.service.LoeLocationService;

@Validated
@RestController
@RequestMapping("/api/v1/outages/locations")
@RequiredArgsConstructor
public class OutageLocationsController {

    private static final CacheControl LOCATIONS_CACHE_CONTROL =
            CacheControl.maxAge(Duration.ofHours(12)).cachePrivate();

    private final LoeLocationService locationService;

    @GetMapping("/cities")
    public ResponseEntity<List<CityDto>> getCities() {
        return okCached(locationService.getCities());
    }

    @GetMapping("/cities/{cityId}/streets")
    public ResponseEntity<List<StreetDto>> getStreets(@PathVariable @Positive long cityId) {
        return okCached(locationService.getStreets(cityId));
    }

    @GetMapping("/cities/{cityId}/streets/{streetId}/buildings")
    public ResponseEntity<List<BuildingGroupDto>> getBuildings(
            @PathVariable @Positive long cityId, @PathVariable @Positive long streetId) {
        return okCached(locationService.getBuildingsWithGroups(cityId, streetId));
    }

    private <T> ResponseEntity<T> okCached(T body) {
        return ResponseEntity.ok().cacheControl(LOCATIONS_CACHE_CONTROL).body(body);
    }
}
