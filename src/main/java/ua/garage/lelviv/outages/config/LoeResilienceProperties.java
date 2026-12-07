package ua.garage.lelviv.outages.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.outages.resilience")
public record LoeResilienceProperties(
        @Min(1) @DefaultValue("3") int retryMaxAttempts,
        @NotNull @DefaultValue("300ms") Duration retryWaitDuration,
        @Min(1) @DefaultValue("2") double retryBackoffMultiplier,
        @Min(2) @DefaultValue("10") int slidingWindowSize,
        @Min(1) @Max(100) @DefaultValue("50") float failureRateThreshold,
        @NotNull @DefaultValue("15s") Duration waitDurationInOpenState,
        @Min(1) @DefaultValue("3") int permittedCallsInHalfOpen) {}
