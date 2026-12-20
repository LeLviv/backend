package ua.garage.lelviv.events.entities;

public record EmbeddingStatusResponse(
        String provider, String model, int dimensions, long totalEvents, long withEmbedding, long withoutEmbedding) {}
