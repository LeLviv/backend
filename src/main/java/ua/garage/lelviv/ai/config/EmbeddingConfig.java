package ua.garage.lelviv.ai.config;

import com.google.genai.Client;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import ua.garage.lelviv.ai.client.GeminiEmbeddingModel;

@Configuration
@ConditionalOnProperty(name = "app.ai.embeddings.mock", havingValue = "false", matchIfMissing = true)
@EnableConfigurationProperties({GeminiProviderProperties.class, GeminiEmbeddingProperties.class})
public class EmbeddingConfig {

    @Bean
    @Primary
    @ConditionalOnProperty(name = "app.ai.embeddings.provider", havingValue = "gemini")
    public EmbeddingModel geminiEmbeddingModel(
            GeminiProviderProperties geminiProperties, GeminiEmbeddingProperties embeddingProperties) {
        Client client = GeminiAiClientConfig.buildClient(geminiProperties);
        return new GeminiEmbeddingModel(client, embeddingProperties);
    }
}
