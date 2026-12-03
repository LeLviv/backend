package ua.garage.lelviv.outages.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties({LoeOutagesProperties.class, LoePowerApiProperties.class})
public class LoeOutagesConfig {

    public static final String CITIES_CACHE = "outagesCitiesCache";
    public static final String STREETS_CACHE = "outagesStreetsCache";
    public static final String BUILDINGS_CACHE = "outagesBuildingsCache";

    @Bean
    public RestClient loeOutagesRestClient(LoeOutagesProperties properties) {
        return createRestClient(properties.baseUrl(), properties.connectTimeout(), properties.readTimeout())
                .defaultHeader(HttpHeaders.ACCEPT_ENCODING, "gzip")
                .build();
    }

    @Bean
    public RestClient loePowerApiRestClient(LoePowerApiProperties properties) {
        return createRestClient(properties.baseUrl(), properties.connectTimeout(), properties.readTimeout())
                .build();
    }

    @Bean
    @Primary
    public CacheManager outagesLocationsCacheManager(LoePowerApiProperties properties) {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        for (String cacheName : java.util.List.of(CITIES_CACHE, STREETS_CACHE, BUILDINGS_CACHE)) {
            cacheManager.registerCustomCache(
                    cacheName,
                    Caffeine.newBuilder()
                            .expireAfterWrite(properties.cacheTtl())
                            .maximumSize(properties.cacheMaxSize())
                            .build());
        }
        return cacheManager;
    }

    private RestClient.Builder createRestClient(String baseUrl, Duration connectTimeout, Duration readTimeout) {
        var httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();

        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    }
}
