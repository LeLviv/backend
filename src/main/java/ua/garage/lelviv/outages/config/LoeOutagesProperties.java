package ua.garage.lelviv.outages.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.outages.loe")
public record LoeOutagesProperties(
        @NotBlank @URL @DefaultValue("https://api.loe.lviv.ua")
        String baseUrl,

        @NotBlank @DefaultValue("/api/menus") String menusPath,
        @NotBlank @DefaultValue("photo-grafic") String menuType,
        @NotNull @DefaultValue("3s") Duration connectTimeout,
        @NotNull @DefaultValue("10s") Duration readTimeout,
        @NotNull @DefaultValue("1m") Duration cacheTtl) {}
