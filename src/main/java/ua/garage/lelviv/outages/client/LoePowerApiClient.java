package ua.garage.lelviv.outages.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import ua.garage.lelviv.outages.config.LoeOutagesResilienceConfig;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoePowerApiClient {

    private static final String PAGINATION_PARAM = "pagination";

    @Qualifier("loePowerApiRestClient")
    private final RestClient loePowerApiRestClient;

    private final JsonMapper jsonMapper;

    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE)
    public List<PwCityResponse> fetchCities() {
        log.debug("Fetching all cities from LOE power-api");
        return fetchList(
                uriBuilder -> uriBuilder
                        .path("/api/pw_cities")
                        .queryParam(PAGINATION_PARAM, false)
                        .build(),
                PwCityResponse.class,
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
                PwStreetResponse.class,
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
                PwAccountResponse.class,
                "buildings");
    }

    private <T> List<T> fetchList(Function<UriBuilder, URI> uriFunction, Class<T> elementClass, String resourceName) {
        try {
            return loePowerApiRestClient.get().uri(uriFunction).exchange((_, response) -> {
                if (response.getStatusCode().isError()) {
                    throw new LoeOutagesFetchException(
                            "LOE power-api returned HTTP status " + response.getStatusCode() + " for " + resourceName);
                }
                try (InputStream bodyStream = LoeHttpResponseUtils.unwrapContentEncoding(response)) {
                    JsonNode root = jsonMapper.readTree(bodyStream);
                    if (root == null || root.isNull()) {
                        return List.of();
                    }
                    JsonNode arrayNode = root.isArray() ? root : root.get("hydra:member");
                    if (arrayNode == null || !arrayNode.isArray()) {
                        return List.of();
                    }
                    List<T> items = new ArrayList<>(arrayNode.size());
                    for (JsonNode item : arrayNode) {
                        items.add(jsonMapper.treeToValue(item, elementClass));
                    }
                    return items;
                }
            });
        } catch (LoeOutagesFetchException ex) {
            log.error("LOE power-api error for {}: {}", resourceName, ex.getMessage());
            throw ex;
        } catch (RestClientException | JacksonException ex) {
            log.error("Failed to fetch {} from LOE power-api: {}", resourceName, ex.getMessage(), ex);
            throw new LoeOutagesFetchException("Failed to fetch " + resourceName + " from LOE power-api", ex);
        }
    }

    public record PwOtgRef(String name) {}

    public record PwCityResponse(long id, String name, PwOtgRef otg) {}

    public record PwStreetResponse(long id, String name) {}

    public record PwAccountResponse(String buildingName, String chergGpv) {}
}
