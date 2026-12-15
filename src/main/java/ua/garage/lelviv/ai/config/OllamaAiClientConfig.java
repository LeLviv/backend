package ua.garage.lelviv.ai.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.ai.client.AiClient;
import ua.garage.lelviv.ai.client.OllamaAiClient;
import ua.garage.lelviv.ai.exception.AiServiceUnavailableException;

@Slf4j
@Configuration
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "ollama")
@EnableConfigurationProperties(OllamaProviderProperties.class)
public class OllamaAiClientConfig {

    @Bean
    public RestClient ollamaRestClient(OllamaProviderProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        Duration timeout = properties.timeout();
        if (timeout != null) {
            requestFactory.setConnectTimeout(timeout);
            requestFactory.setReadTimeout(timeout);
        }

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .defaultHeader("Accept", MediaType.APPLICATION_NDJSON_VALUE)
                .defaultStatusHandler(HttpStatusCode::isError, (_, response) -> {
                    String errorBody;
                    try (InputStream in = response.getBody()) {
                        errorBody = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    } catch (IOException ignored) {
                        errorBody = "";
                    }
                    log.error("Ollama returned error status {} with body: {}", response.getStatusCode(), errorBody);
                    throw new AiServiceUnavailableException();
                });

        String apiKey = properties.apiKey();
        if (apiKey != null && !apiKey.isBlank()) {
            builder.defaultHeader("Authorization", "Bearer " + apiKey.trim());
        }

        return builder.build();
    }

    @Bean
    public AiClient ollamaAiClient(
            @Qualifier("ollamaRestClient") RestClient ollamaRestClient,
            ObjectMapper objectMapper,
            OllamaProviderProperties properties) {
        return new OllamaAiClient(ollamaRestClient, objectMapper, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return mapper;
    }
}
