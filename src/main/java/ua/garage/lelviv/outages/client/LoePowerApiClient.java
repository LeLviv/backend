package ua.garage.lelviv.outages.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;
import ua.garage.lelviv.outages.config.LoeOutagesResilienceConfig;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoePowerApiClient {

    private static final String PAGINATION_PARAM = "pagination";
    private static final ParameterizedTypeReference<List<PwCityResponse>> CITIES_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<PwStreetResponse>> STREETS_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<PwAccountResponse>> ACCOUNTS_TYPE =
            new ParameterizedTypeReference<>() {};

    @Qualifier("loePowerApiRestClient")
    private final RestClient loePowerApiRestClient;

    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    public List<PwCityResponse> fetchCities() {
        log.debug("Fetching all cities from LOE power-api");
        return fetchList(
                uriBuilder -> uriBuilder
                        .path("/api/pw_cities")
                        .queryParam(PAGINATION_PARAM, false)
                        .build(),
                CITIES_TYPE,
                "cities");
    }

    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    public List<PwStreetResponse> fetchStreets(long cityId) {
        log.debug("Fetching all streets from LOE power-api (cityId={})", cityId);
        return fetchList(
                uriBuilder -> uriBuilder
                        .path("/api/pw_streets")
                        .queryParam(PAGINATION_PARAM, false)
                        .queryParam("city.id", cityId)
                        .build(),
                STREETS_TYPE,
                "streets");
    }

    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    public List<PwAccountResponse> fetchAccounts(long cityId, long streetId) {
        log.debug("Fetching all accounts from LOE power-api (cityId={}, streetId={})", cityId, streetId);
        return fetchList(
                uriBuilder -> uriBuilder
                        .path("/api/pw_accounts")
                        .queryParam(PAGINATION_PARAM, false)
                        .queryParam("city.id", cityId)
                        .queryParam("street.id", streetId)
                        .build(),
                ACCOUNTS_TYPE,
                "buildings");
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

    public record PwOtgRef(String name) {}

    public record PwCityResponse(long id, String name, PwOtgRef otg) {}

    public record PwStreetResponse(long id, String name) {}

    public record PwAccountResponse(String buildingName, String chergGpv) {}
}
