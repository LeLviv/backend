package ua.garage.lelviv.events.entities;

import java.time.LocalDateTime;

public record EventResponse(
        Long id,
        String title,
        String host,
        String category,
        String thumbnailUrl,
        String description,
        LocalDateTime createdAt,
        LocalDateTime eventStart,
        LocalDateTime eventEnd,
        String location,
        String closestStation,
        Integer price,
        String electricityGroup,
        String url) {}
