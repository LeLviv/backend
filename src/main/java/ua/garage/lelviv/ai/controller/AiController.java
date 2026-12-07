package ua.garage.lelviv.ai.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ua.garage.lelviv.ai.config.AiBaseProperties;
import ua.garage.lelviv.ai.entity.ChatRequest;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.entity.DayPlanRequest;
import ua.garage.lelviv.ai.entity.DayPlanResponse;
import ua.garage.lelviv.ai.service.AiService;
import ua.garage.lelviv.ai.service.DayPlanService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.ExecutorService;

@Slf4j
@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiController {

    @Qualifier("aiStreamExecutor")
    private final ExecutorService streamExecutor;
    private final AiService aiService;
    private final DayPlanService dayPlanService;
    private final AiBaseProperties properties;

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> ask(@Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(aiService.ask(request.query()));
    }

    @PostMapping("/chat/stream")
    public SseEmitter streamAsk(@Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(properties.streamTimeout().toMillis());

        emitter.onTimeout(() -> {
            log.warn("Ai ask SSE stream timed out");
            emitter.complete();
        });
        emitter.onError(ex -> log.debug("Ai ask SSE stream closed with error", ex));

        streamExecutor.execute(() -> {
            try {
                aiService.askStream(request.query(), chunk -> sendChunk(emitter, chunk));
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (UncheckedIOException ex) {
                log.debug("Client disconnected during ai ask SSE stream", ex);
                emitter.complete();
            } catch (Exception ex) {
                log.error("Failed to stream ai ask", ex);
                emitter.completeWithError(ex);
            }
        });

        return emitter;
    }

    @PostMapping("/plan")
    public ResponseEntity<DayPlanResponse> plan(@Valid @RequestBody DayPlanRequest request) {
        return ResponseEntity.ok(dayPlanService.generatePlan(request));
    }

    @PostMapping(path = "/plan/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamPlan(@Valid @RequestBody DayPlanRequest request) {
        SseEmitter emitter = new SseEmitter(properties.streamTimeout().toMillis());

        emitter.onTimeout(() -> {
            log.warn("Day plan SSE stream timed out");
            emitter.complete();
        });
        emitter.onError(ex -> log.debug("Day plan SSE stream closed with error", ex));

        streamExecutor.execute(() -> {
            try {
                dayPlanService.generatePlanStream(request, chunk -> sendChunk(emitter, chunk));
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (UncheckedIOException ex) {
                log.debug("Client disconnected during day plan SSE stream", ex);
                emitter.complete();
            } catch (Exception ex) {
                log.error("Failed to stream day plan", ex);
                emitter.completeWithError(ex);
            }
        });

        return emitter;
    }

    private void sendChunk(SseEmitter emitter, String chunk) {
        try {
            emitter.send(SseEmitter.event()
                    .name("chunk")
                    .data(chunk, MediaType.TEXT_PLAIN));
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to send SSE chunk to client", ex);
        }
    }
}
