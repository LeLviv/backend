package ua.garage.lelviv.authorization.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.jwt")
@Valid
public record JwtProperties(
        @NotNull(message = "JWT token is empty. Set a valid JWT token")
        @NotEmpty(message = "JWT token is empty. Set a valid JWT token")
        String SECRET_KEY) {}
