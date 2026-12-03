package ua.garage.lelviv.outages.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.outages.power-api")
public record LoePowerApiProperties(
        @NotBlank @URL @DefaultValue("https://power-api.loe.lviv.ua")
        String baseUrl,

        @NotNull @DefaultValue("3s") Duration connectTimeout,
        @NotNull @DefaultValue("10s") Duration readTimeout,
        @NotNull @DefaultValue("12h") Duration cacheTtl,
        @Min(10) @DefaultValue("2000") long cacheMaxSize) {}
