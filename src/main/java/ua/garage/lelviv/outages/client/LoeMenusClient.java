package ua.garage.lelviv.outages.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.zip.GZIPInputStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import ua.garage.lelviv.outages.config.LoeOutagesProperties;
import ua.garage.lelviv.outages.config.LoeOutagesResilienceConfig;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;
import ua.garage.lelviv.outages.parser.LoeMenuStreamParser;
import ua.garage.lelviv.outages.parser.LoeMenusRaw;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoeMenusClient {

    @Qualifier("loeOutagesRestClient")
    private final RestClient loeOutagesRestClient;

    private final LoeOutagesProperties properties;
    private final LoeMenuStreamParser menuStreamParser;

    @CircuitBreaker(name = LoeOutagesResilienceConfig.LOE_OUTAGES_RESILIENCE)
    @Retry(name = LoeOutagesResilienceConfig.LOE_OUTAGES_RESILIENCE)
    public FetchResult fetchMenus(String currentETag) {
        try {
            return loeOutagesRestClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(properties.menusPath())
                            .queryParam("page", 1)
                            .queryParam("type", properties.menuType())
                            .build())
                    .headers(headers -> {
                        if (currentETag != null) {
                            headers.setIfNoneMatch(currentETag);
                        }
                    })
                    .exchange((_, response) -> {
                        Instant fetchedAt = Instant.now();
                        if (response.getStatusCode().value() == HttpStatus.NOT_MODIFIED.value()) {
                            return new FetchResult(true, currentETag, fetchedAt, null);
                        }
                        if (response.getStatusCode().isError()) {
                            log.error("LOE API returned error status: {}", response.getStatusCode());
                            throw new LoeOutagesFetchException(
                                    "LOE API returned HTTP status " + response.getStatusCode());
                        }

                        String newETag = response.getHeaders().getETag();
                        String normalizedETag = (newETag != null && !newETag.isBlank()) ? newETag : null;
                        try (InputStream bodyStream = unwrapContentEncoding(
                                response.getBody(), response.getHeaders().getFirst(HttpHeaders.CONTENT_ENCODING))) {
                            LoeMenusRaw raw = menuStreamParser.extractTodayAndTomorrow(bodyStream);
                            return new FetchResult(false, normalizedETag, fetchedAt, raw);
                        }
                    });
        } catch (LoeOutagesFetchException | LoeOutagesParseException ex) {
            throw ex;
        } catch (RestClientException ex) {
            log.error("Failed to fetch outage schedule from LOE API: {}", ex.getMessage(), ex);
            throw new LoeOutagesFetchException("Failed to fetch outage schedule from LOE API", ex);
        }
    }

    private InputStream unwrapContentEncoding(InputStream body, String contentEncoding) throws IOException {
        if (contentEncoding != null && contentEncoding.toLowerCase().contains("gzip")) {
            log.debug("Decompressing gzip LOE API response stream");
            return new GZIPInputStream(body);
        }
        return body;
    }

    public record FetchResult(boolean notModified, String eTag, Instant fetchedAt, LoeMenusRaw raw) {}
}
