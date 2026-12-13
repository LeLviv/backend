package ua.garage.lelviv.bus_routes.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.vehicle.static")
@Validated
public record GtfsStaticProperties(
        @NotNull Resource archive,
        @NotBlank @URL String downloadUrl,
        @DefaultValue("12h") Duration refreshInterval,
        @DefaultValue("15s") Duration initialDelay,
        boolean failFastOnStartup,
        @DefaultValue("10s") Duration connectTimeout,
        @DefaultValue("2m") Duration readTimeout) {}
