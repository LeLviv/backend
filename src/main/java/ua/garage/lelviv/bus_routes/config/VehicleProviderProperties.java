package ua.garage.lelviv.bus_routes.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.vehicle.provider")
public record VehicleProviderProperties(
        @NotBlank(message = "Base URL is required") @URL(message = "Base URL must be a valid URL")
        String baseUrl,

        @NotNull @DefaultValue("2s") Duration connectTimeout,

        @NotNull @DefaultValue("5s") Duration readTimeout,
        @NotNull @DefaultValue("12s") Duration cacheTtl) {}
