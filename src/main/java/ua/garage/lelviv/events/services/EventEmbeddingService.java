package ua.garage.lelviv.events.services;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.events.entities.Event;

@Service
@RequiredArgsConstructor
public class EventEmbeddingService {

    private final EmbeddingModel embeddingModel;

    public float[] computeEmbedding(Event event) {
        String prompt = buildEmbeddingPrompt(event);
        return embeddingModel.embed(prompt);
    }

    public List<float[]> computeEmbeddings(List<Event> events) {
        if (events.isEmpty()) {
            return List.of();
        }
        List<String> prompts = events.stream().map(this::buildEmbeddingPrompt).toList();
        return embeddingModel.embed(prompts);
    }

    public float[] computeEmbedding(String text) {
        return embeddingModel.embed(text);
    }

    public int getDimensions() {
        return embeddingModel.dimensions();
    }

    /**
     * Builds a clean, semantic text representation of an event for embedding generation.
     * Edit this method to adjust which event fields and phrasing are sent to the embedding model.
     */
    protected String buildEmbeddingPrompt(Event event) {
        List<String> parts = new ArrayList<>();
        addIfPresent(parts, "Event", event.getTitle());
        addIfPresent(parts, "Category", event.getCategory());
        addIfPresent(parts, "Hosted by", event.getHost());
        addIfPresent(parts, "Location", event.getLocation());
        if (event.getPrice() != null) {
            parts.add(event.getPrice() == 0 ? "Price: Free" : "Price: " + event.getPrice() + " UAH");
        }
        addIfPresent(parts, "Description", event.getDescription());
        return String.join("\n", parts);
    }

    private static void addIfPresent(List<String> parts, String label, String value) {
        if (value != null && !value.isBlank()) {
            parts.add(label + ": " + value.strip());
        }
    }
}
