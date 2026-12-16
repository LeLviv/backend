package ua.garage.lelviv.ai.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.io.UncheckedIOException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.ai.client.AiClient;
import ua.garage.lelviv.ai.client.FallbackAiClient;
import ua.garage.lelviv.ai.client.GeminiClient;
import ua.garage.lelviv.ai.client.OllamaAiClient;

@Configuration
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "fallback")
@EnableConfigurationProperties({
    OllamaProviderProperties.class,
    GeminiProviderProperties.class,
    AiFallbackProperties.class
})
public class FallbackAiClientConfig {

    public static final String OLLAMA_PRIMARY_CIRCUIT_BREAKER = "ai-ollama-primary";

    @Bean
    public AiClient fallbackAiClient(
            OllamaProviderProperties ollamaProperties,
            GeminiProviderProperties geminiProperties,
            AiFallbackProperties fallbackProperties,
            CircuitBreakerRegistry circuitBreakerRegistry,
            ObjectMapper objectMapper) {
        RestClient ollamaRestClient = OllamaAiClientConfig.buildRestClient(ollamaProperties);
        AiClient primary = new OllamaAiClient(ollamaRestClient, objectMapper, ollamaProperties);

        Client geminiSdkClient = GeminiAiClientConfig.buildClient(geminiProperties);
        AiClient fallback = new GeminiClient(geminiSdkClient, geminiProperties);

        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .slidingWindowSize(fallbackProperties.slidingWindowSize())
                .failureRateThreshold(fallbackProperties.failureRateThreshold())
                .waitDurationInOpenState(fallbackProperties.waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(fallbackProperties.permittedCallsInHalfOpen())
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .ignoreExceptions(UncheckedIOException.class)
                .build();

        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(OLLAMA_PRIMARY_CIRCUIT_BREAKER, cbConfig);

        return new FallbackAiClient(primary, fallback, circuitBreaker);
    }
}
