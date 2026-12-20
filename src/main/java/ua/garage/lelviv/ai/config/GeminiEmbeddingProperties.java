package ua.garage.lelviv.ai.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.ai.embeddings.gemini")
public record GeminiEmbeddingProperties(
        @NotBlank String model, @Min(1) int dimensions) {}
