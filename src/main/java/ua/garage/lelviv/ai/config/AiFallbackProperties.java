package ua.garage.lelviv.ai.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.ai.fallback.circuit-breaker")
public record AiFallbackProperties(
        @Min(1) int slidingWindowSize,
        @DecimalMin("1.0") @DecimalMax("100.0") float failureRateThreshold,
        @NotNull Duration waitDurationInOpenState,
        @Min(1) int permittedCallsInHalfOpen) {}
