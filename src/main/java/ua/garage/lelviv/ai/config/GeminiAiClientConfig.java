package ua.garage.lelviv.ai.config;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ua.garage.lelviv.ai.client.AiClient;
import ua.garage.lelviv.ai.client.GeminiClient;

@Configuration
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "gemini")
@EnableConfigurationProperties(GeminiProviderProperties.class)
public class GeminiAiClientConfig {

    @Bean
    public AiClient geminiClient(Client client, GeminiProviderProperties properties) {
        return new GeminiClient(client, properties);
    }

    @Bean
    public Client client(GeminiProviderProperties properties) {
        return buildClient(properties);
    }

    static Client buildClient(GeminiProviderProperties properties) {
        return Client.builder()
                .httpOptions(HttpOptions.builder()
                        .timeout(Math.toIntExact(properties.timeout().toMillis()))
                        .build())
                .apiKey(properties.apiKey())
                .build();
    }
}
