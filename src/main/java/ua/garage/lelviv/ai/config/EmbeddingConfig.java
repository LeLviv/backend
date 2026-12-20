package ua.garage.lelviv.ai.config;

import com.google.genai.Client;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import ua.garage.lelviv.ai.client.GeminiEmbeddingModel;

@Configuration
@ConditionalOnProperty(name = "app.ai.embeddings.mock", havingValue = "false", matchIfMissing = true)
@EnableConfigurationProperties({
    GeminiProviderProperties.class,
    GeminiEmbeddingProperties.class,
    AiFallbackProperties.class
})
public class EmbeddingConfig {

    public static final String GEMINI_EMBEDDING_CIRCUIT_BREAKER = "ai-gemini-embedding";

    @Bean
    @Primary
    @ConditionalOnProperty(name = "app.ai.embeddings.provider", havingValue = "gemini")
    public EmbeddingModel geminiEmbeddingModel(
            GeminiProviderProperties geminiProperties,
            GeminiEmbeddingProperties embeddingProperties,
            AiFallbackProperties fallbackProperties,
            CircuitBreakerRegistry circuitBreakerRegistry) {
        Client client = GeminiAiClientConfig.buildClient(geminiProperties);
        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .slidingWindowSize(fallbackProperties.slidingWindowSize())
                .failureRateThreshold(fallbackProperties.failureRateThreshold())
                .waitDurationInOpenState(fallbackProperties.waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(fallbackProperties.permittedCallsInHalfOpen())
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .build();
        CircuitBreaker circuitBreaker =
                circuitBreakerRegistry.circuitBreaker(GEMINI_EMBEDDING_CIRCUIT_BREAKER, cbConfig);
        return new GeminiEmbeddingModel(client, embeddingProperties, circuitBreaker);
    }
}
