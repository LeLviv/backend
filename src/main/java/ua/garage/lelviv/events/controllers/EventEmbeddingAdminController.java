package ua.garage.lelviv.events.controllers;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ua.garage.lelviv.events.entities.EmbeddingRegenerateResponse;
import ua.garage.lelviv.events.entities.EmbeddingStatusResponse;
import ua.garage.lelviv.events.entities.EventResponse;
import ua.garage.lelviv.events.services.EventEmbeddingService;
import ua.garage.lelviv.events.services.EventService;

@RestController
@RequestMapping("/api/admin/events/embeddings")
@PreAuthorize("hasAuthority('ADMIN')")
@RequiredArgsConstructor
@Validated
public class EventEmbeddingAdminController {

    private final EventEmbeddingService eventEmbeddingService;
    private final EventService eventService;
    private final Environment environment;

    @GetMapping("/status")
    public EmbeddingStatusResponse getStatus() {
        boolean mockEnabled = environment.getProperty("app.ai.embeddings.mock", Boolean.class, false);
        String provider;
        String model;
        if (mockEnabled) {
            provider = "mock";
            model = "mock-sha256";
        } else {
            provider = environment.getProperty("app.ai.embeddings.provider", "ollama");
            model = "gemini".equalsIgnoreCase(provider)
                    ? environment.getProperty("app.ai.embeddings.gemini.model", "gemini-embedding-001")
                    : environment.getProperty("spring.ai.ollama.embedding.model", "qwen3-embedding:0.6B");
        }
        return eventService.getEmbeddingStatus(provider, model);
    }

    @GetMapping("/search")
    public List<EventResponse> searchSimilarEvents(
            @RequestParam @NotBlank @Size(max = 1000) String query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "false") boolean freeOnly,
            @RequestParam(defaultValue = "false") boolean upcomingOnly,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        float[] targetVector = eventEmbeddingService.computeEmbedding(query);
        return eventService.searchSimilarEvents(targetVector, from, to, freeOnly, upcomingOnly, limit);
    }

    @PostMapping("/regenerate")
    public EmbeddingRegenerateResponse regenerateAllEmbeddings(
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int batchSize,
            @RequestParam(defaultValue = "500") @Min(0) @Max(10000) long delayMs) {
        return eventService.regenerateAllEmbeddings(batchSize, delayMs);
    }
}
