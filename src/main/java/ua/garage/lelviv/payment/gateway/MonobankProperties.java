package ua.garage.lelviv.payment.gateway;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.payment.monobank")
public record MonobankProperties(
        String baseUrl,
        String token,
        String redirectUrl,
        @NotBlank String webhookUrl) {}
