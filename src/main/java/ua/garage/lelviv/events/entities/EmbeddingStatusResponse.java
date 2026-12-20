package ua.garage.lelviv.events.entities;

import java.util.Map;

public record EmbeddingStatusResponse(
        String provider,
        String model,
        int dimensions,
        long totalEvents,
        long withEmbedding,
        long withoutEmbedding,
        Map<String, Long> byModel) {}
