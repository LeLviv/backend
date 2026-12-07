package ua.garage.lelviv.ai.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.URL;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;

@Validated
@ConfigurationProperties("app.ai.ollama")
public record OllamaProviderProperties(

        @NotNull @URL String baseUrl,
        @NotBlank String model,
        String apiKey,
        @NotNull Duration timeout,
        Generation generation
) {
    public record Generation(
            Double temperature,
            Integer maxOutputTokens,
            Boolean thinkingEnabled
    ) {}

}
