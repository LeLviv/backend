package ua.garage.lelviv.ai.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.ai.ollama")
public record OllamaProviderProperties(
        @NotNull @URL String baseUrl,
        @NotBlank String model,
        String apiKey,
        Duration connectTimeout,
        @NotNull Duration timeout,
        Generation generation) {
    public record Generation(Double temperature, Integer maxOutputTokens, Boolean thinkingEnabled) {}
}
