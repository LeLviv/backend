package ua.garage.lelviv.outages.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;
import ua.garage.lelviv.outages.config.LoeOutagesConfig;
import ua.garage.lelviv.outages.config.LoeOutagesResilienceConfig;
import ua.garage.lelviv.outages.dto.location.BuildingGroupDto;
import ua.garage.lelviv.outages.dto.location.CityDto;
import ua.garage.lelviv.outages.dto.location.StreetDto;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoeLocationService {

    private static final String PAGINATION_PARAM = "pagination";
    private static final ParameterizedTypeReference<List<PwCityResponse>> CITIES_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<PwStreetResponse>> STREETS_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<PwAccountResponse>> ACCOUNTS_TYPE =
            new ParameterizedTypeReference<>() {};

    @Qualifier("loePowerApiRestClient")
    private final RestClient loePowerApiRestClient;

    @Cacheable(
            cacheManager = "outagesLocationsCacheManager",
            value = LoeOutagesConfig.CITIES_CACHE,
            key = "'all'",
            sync = true)
    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    public List<CityDto> getCities() {
        log.debug("Fetching all cities from LOE power-api");
        List<PwCityResponse> response = fetchList(
                uriBuilder -> uriBuilder
                        .path("/api/pw_cities")
                        .queryParam(PAGINATION_PARAM, false)
                        .build(),
                CITIES_TYPE,
                "cities");
        return response.stream()
                .map(c ->
                        new CityDto(c.id(), c.name(), c.otg() != null ? c.otg().name() : null))
                .toList();
    }

    @Cacheable(
            cacheManager = "outagesLocationsCacheManager",
            value = LoeOutagesConfig.STREETS_CACHE,
            key = "#cityId",
            sync = true)
    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    public List<StreetDto> getStreets(long cityId) {
        log.debug("Fetching all streets from LOE power-api (cityId={})", cityId);
        List<PwStreetResponse> response = fetchList(
                uriBuilder -> uriBuilder
                        .path("/api/pw_streets")
                        .queryParam(PAGINATION_PARAM, false)
                        .queryParam("city.id", cityId)
                        .build(),
                STREETS_TYPE,
                "streets");
        return response.stream().map(s -> new StreetDto(s.id(), s.name())).toList();
    }

    @Cacheable(
            cacheManager = "outagesLocationsCacheManager",
            value = LoeOutagesConfig.BUILDINGS_CACHE,
            key = "#cityId + '_' + #streetId",
            sync = true)
    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    public List<BuildingGroupDto> getBuildingsWithGroups(long cityId, long streetId) {
        log.debug(
                "Fetching all buildings and GPV groups from LOE power-api (cityId={}, streetId={})", cityId, streetId);
        List<PwAccountResponse> response = fetchList(
                uriBuilder -> uriBuilder
                        .path("/api/pw_accounts")
                        .queryParam(PAGINATION_PARAM, false)
                        .queryParam("city.id", cityId)
                        .queryParam("street.id", streetId)
                        .build(),
                ACCOUNTS_TYPE,
                "buildings");

        Map<String, BuildingGroupDto> uniqueBuildings = new LinkedHashMap<>();
        for (PwAccountResponse acc : response) {
            String buildingName = normalize(acc.buildingName());
            String group = normalize(acc.chergGpv());
            if (buildingName != null && group != null) {
                uniqueBuildings.putIfAbsent(buildingName, new BuildingGroupDto(buildingName, group));
            }
        }
        return List.copyOf(uniqueBuildings.values());
    }

    private <T> List<T> fetchList(
            Function<UriBuilder, URI> uriFunction, ParameterizedTypeReference<List<T>> typeRef, String resourceName) {
        try {
            List<T> result = loePowerApiRestClient
                    .get()
                    .uri(uriFunction)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (_, response) -> {
                        throw new LoeOutagesFetchException("LOE power-api returned HTTP status "
                                + response.getStatusCode() + " for " + resourceName);
                    })
                    .body(typeRef);
            return Optional.ofNullable(result).orElseGet(List::of);
        } catch (LoeOutagesFetchException ex) {
            log.error("LOE power-api error for {}: {}", resourceName, ex.getMessage());
            throw ex;
        } catch (RestClientException ex) {
            log.error("Failed to fetch {} from LOE power-api: {}", resourceName, ex.getMessage(), ex);
            throw new LoeOutagesFetchException("Failed to fetch " + resourceName + " from LOE power-api", ex);
        }
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private record PwOtgRef(String name) {}

    private record PwCityResponse(long id, String name, PwOtgRef otg) {}

    private record PwStreetResponse(long id, String name) {}

    private record PwAccountResponse(String buildingName, String chergGpv) {}
}
