package ua.garage.lelviv.outages.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import jakarta.annotation.PostConstruct;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;

@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(LoeResilienceProperties.class)
public class LoeOutagesResilienceConfig {

    public static final String LOE_OUTAGES_RESILIENCE = "loe-outages";
    public static final String LOE_POWER_API_RESILIENCE = "loe-power-api";

    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;
    private final LoeResilienceProperties properties;

    @PostConstruct
    void registerOutagesResilienceInstances() {
        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .slidingWindowSize(properties.slidingWindowSize())
                .failureRateThreshold(properties.failureRateThreshold())
                .waitDurationInOpenState(properties.waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(properties.permittedCallsInHalfOpen())
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .ignoreExceptions(LoeOutagesParseException.class)
                .build();

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(properties.retryMaxAttempts())
                .intervalFunction(IntervalFunction.ofExponentialBackoff(
                        properties.retryWaitDuration(), properties.retryBackoffMultiplier()))
                .retryExceptions(LoeOutagesFetchException.class)
                .build();

        for (String name : List.of(LOE_OUTAGES_RESILIENCE, LOE_POWER_API_RESILIENCE)) {
            circuitBreakerRegistry.circuitBreaker(name, cbConfig);
            retryRegistry.retry(name, retryConfig);
        }
    }
}
