package ua.garage.lelviv.ai.client;

import com.google.genai.Client;
import com.google.genai.types.ContentEmbedding;
import com.google.genai.types.EmbedContentConfig;
import com.google.genai.types.EmbedContentResponse;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import ua.garage.lelviv.ai.config.GeminiEmbeddingProperties;
import ua.garage.lelviv.ai.exception.AiServiceUnavailableException;

@Slf4j
@RequiredArgsConstructor
public class GeminiEmbeddingModel implements EmbeddingModel {

    private final Client client;
    private final GeminiEmbeddingProperties properties;
    private final CircuitBreaker circuitBreaker;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> instructions = request.getInstructions();
        if (instructions == null || instructions.isEmpty()) {
            return new EmbeddingResponse(List.of());
        }

        try {
            return circuitBreaker.executeSupplier(() -> fetchEmbeddings(instructions));
        } catch (CallNotPermittedException ex) {
            log.warn("Gemini embedding circuit breaker is open, rejecting request");
            throw new AiServiceUnavailableException();
        }
    }

    private EmbeddingResponse fetchEmbeddings(List<String> instructions) {
        try {
            EmbedContentConfig config = EmbedContentConfig.builder()
                    .outputDimensionality(properties.dimensions())
                    .build();

            EmbedContentResponse response = client.models.embedContent(properties.model(), instructions, config);
            List<ContentEmbedding> contentEmbeddings = response.embeddings().orElseThrow();

            List<Embedding> embeddings = new ArrayList<>(contentEmbeddings.size());
            for (int i = 0; i < contentEmbeddings.size(); i++) {
                List<Float> values = contentEmbeddings.get(i).values().orElseThrow();
                embeddings.add(new Embedding(toFloatArray(values), i));
            }
            return new EmbeddingResponse(embeddings);
        } catch (Exception ex) {
            log.error("Failed to generate embeddings via Gemini API", ex);
            throw new AiServiceUnavailableException();
        }
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText());
    }

    @Override
    public int dimensions() {
        return properties.dimensions();
    }

    private static float[] toFloatArray(List<Float> values) {
        float[] result = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i);
        }
        return result;
    }
}
