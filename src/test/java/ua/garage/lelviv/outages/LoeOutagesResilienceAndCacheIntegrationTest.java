package ua.garage.lelviv.outages;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.common.cache.DefaultCacheConfig;
import ua.garage.lelviv.outages.client.LoeMenusClient;
import ua.garage.lelviv.outages.client.LoePowerApiClient;
import ua.garage.lelviv.outages.config.LoeOutagesConfig;
import ua.garage.lelviv.outages.config.LoeOutagesResilienceConfig;
import ua.garage.lelviv.outages.dto.location.CityDto;
import ua.garage.lelviv.outages.dto.schedule.OutageSchedulesDto;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;
import ua.garage.lelviv.outages.parser.LoeMenuStreamParser;
import ua.garage.lelviv.outages.parser.LoeScheduleHtmlParser;
import ua.garage.lelviv.outages.service.LoeLocationService;
import ua.garage.lelviv.outages.service.LoeOutagesService;

@SpringBootTest(classes = LoeOutagesResilienceAndCacheIntegrationTest.TestConfig.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class LoeOutagesResilienceAndCacheIntegrationTest {

    private static final String MENUS_JSON = """
            [
              {
                "menuItems": [
                  {
                    "name": "Today",
                    "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p><p>Група 1.1. Електроенергії немає з 08:00 до 11:30.</p></div>"
                  }
                ]
              }
            ]
            """;

    private static final String CITIES_JSON = """
            [{"id": 693, "name": "Львів", "otg": {"name": "Львівська"}}]
            """;

    private static HttpServer server;
    private static int port;
    private static final AtomicInteger MENUS_HITS = new AtomicInteger();
    private static final AtomicInteger CITIES_HITS = new AtomicInteger();
    private static volatile int menusFailCount = 0;
    private static volatile int citiesFailCount = 0;

    @Autowired
    private LoeOutagesService outagesService;

    @Autowired
    private LoeLocationService locationService;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired
    @Qualifier("outagesLocationsCacheManager")
    private CacheManager outagesLocationsCacheManager;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        port = server.getAddress().getPort();

        server.createContext("/api/menus", exchange -> {
            int hit = MENUS_HITS.incrementAndGet();
            if (hit <= menusFailCount) {
                exchange.sendResponseHeaders(500, -1);
                exchange.close();
                return;
            }
            byte[] bytes = MENUS_JSON.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.getResponseHeaders().add("ETag", "\"test-etag\"");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        server.createContext("/api/pw_cities", exchange -> {
            int hit = CITIES_HITS.incrementAndGet();
            if (hit <= citiesFailCount) {
                exchange.sendResponseHeaders(500, -1);
                exchange.close();
                return;
            }
            byte[] bytes = CITIES_JSON.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        server.start();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        String baseUrl = "http://127.0.0.1:" + port;
        registry.add("app.outages.loe.base-url", () -> baseUrl);
        registry.add("app.outages.loe.cache-ttl", () -> "5m");
        registry.add("app.outages.power-api.base-url", () -> baseUrl);
        registry.add("app.outages.resilience.retry-max-attempts", () -> "3");
        registry.add("app.outages.resilience.retry-wait-duration", () -> "10ms");
        registry.add("app.outages.resilience.sliding-window-size", () -> "4");
        registry.add("app.outages.resilience.failure-rate-threshold", () -> "50");
        registry.add("app.outages.resilience.wait-duration-in-open-state", () -> "30s");
    }

    @BeforeEach
    void resetCounters() {
        MENUS_HITS.set(0);
        CITIES_HITS.set(0);
        menusFailCount = 0;
        citiesFailCount = 0;
    }

    @Test
    void inMemoryCacheAndCaffeineCacheServeRepeatedCallsWithoutHttpRequests() {
        OutageSchedulesDto firstSchedule = outagesService.getSchedules();
        OutageSchedulesDto secondSchedule = outagesService.getSchedules();

        assertThat(firstSchedule.today().date()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(secondSchedule).isEqualTo(firstSchedule);
        assertThat(MENUS_HITS.get()).isEqualTo(1);

        List<CityDto> firstCities = locationService.getCities();
        List<CityDto> secondCities = locationService.getCities();

        assertThat(firstCities).hasSize(1);
        assertThat(secondCities).isEqualTo(firstCities);
        assertThat(CITIES_HITS.get()).isEqualTo(1);
        Cache citiesCache = outagesLocationsCacheManager.getCache(LoeOutagesConfig.CITIES_CACHE);
        assertThat(citiesCache).isNotNull();
        assertThat(citiesCache.get("all")).isNotNull();
    }

    @Test
    void retryRecoversFromTransientFailures() {
        citiesFailCount = 2;

        List<CityDto> cities = locationService.getCities();

        assertThat(cities).hasSize(1);
        assertThat(CITIES_HITS.get()).isEqualTo(3);
    }

    @Test
    void circuitBreakerOpensAfterFailuresAndShortCircuitsSubsequentCalls() {
        menusFailCount = 100;

        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(outagesService::getSchedules).isInstanceOf(LoeOutagesFetchException.class);
        }

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(LoeOutagesResilienceConfig.LOE_OUTAGES_RESILIENCE);
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        int hitsBeforeOpenCall = MENUS_HITS.get();
        assertThatThrownBy(outagesService::getSchedules)
                .isInstanceOf(LoeOutagesFetchException.class)
                .hasMessageContaining("temporarily unavailable");
        assertThat(MENUS_HITS.get()).isEqualTo(hitsBeforeOpenCall);
    }

    @Test
    void cachedLocationsAreStillServedWhenPowerApiCircuitBreakerIsOpen() {
        List<CityDto> cached = locationService.getCities();
        assertThat(cached).hasSize(1);
        assertThat(CITIES_HITS.get()).isEqualTo(1);

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(LoeOutagesResilienceConfig.LOE_POWER_API_RESILIENCE);
        cb.transitionToOpenState();

        List<CityDto> fromCache = locationService.getCities();
        assertThat(fromCache).isEqualTo(cached);
        assertThat(CITIES_HITS.get()).isEqualTo(1);
    }

    @Configuration
    @EnableAutoConfiguration(
            exclude = {
                DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class,
                FlywayAutoConfiguration.class
            })
    @EnableCaching
    @Import({
        DefaultCacheConfig.class,
        LoeOutagesConfig.class,
        LoeOutagesResilienceConfig.class,
        LoeMenuStreamParser.class,
        LoeScheduleHtmlParser.class,
        LoeMenusClient.class,
        LoePowerApiClient.class,
        LoeOutagesService.class,
        LoeLocationService.class
    })
    static class TestConfig {

        @Bean
        CacheManager weatherCacheManager() {
            return new ConcurrentMapCacheManager();
        }

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }

        @Bean
        CircuitBreakerRegistry circuitBreakerRegistry() {
            return CircuitBreakerRegistry.ofDefaults();
        }

        @Bean
        RetryRegistry retryRegistry() {
            return RetryRegistry.ofDefaults();
        }
    }
}
