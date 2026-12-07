package ua.garage.lelviv.ai.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.ai.gemini")
public record GeminiProviderProperties(
        @NotBlank String model,
        @NotBlank String apiKey,
        @NotNull Duration timeout
) {
}
