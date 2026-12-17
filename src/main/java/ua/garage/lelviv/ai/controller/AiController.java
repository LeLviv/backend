package ua.garage.lelviv.ai.controller;

import jakarta.validation.Valid;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.ExecutorService;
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

    @PostMapping(path = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAsk(@Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = createEmitter();
        runSseStream(emitter, () -> aiService.askStream(request.query(), chunk -> sendChunk(emitter, chunk)));

        return emitter;
    }

    @PostMapping("/plan")
    public ResponseEntity<DayPlanResponse> plan(@Valid @RequestBody DayPlanRequest request) {
        return ResponseEntity.ok(dayPlanService.generatePlan(request));
    }

    @PostMapping(path = "/plan/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamPlan(@Valid @RequestBody DayPlanRequest request) {
        SseEmitter emitter = createEmitter();
        runSseStream(emitter, () -> dayPlanService.generatePlanStream(request, chunk -> sendChunk(emitter, chunk)));

        return emitter;
    }

    private void sendChunk(SseEmitter emitter, String chunk) {
        try {
            emitter.send(SseEmitter.event().name("chunk").data(chunk, MediaType.TEXT_PLAIN));
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to send SSE chunk to client", ex);
        }
    }

    private SseEmitter createEmitter() {
        SseEmitter emitter = new SseEmitter(properties.streamTimeout().toMillis());
        emitter.onTimeout(() -> {
            log.warn("SSE stream timed out");
            emitter.complete();
        });
        emitter.onError(ex -> log.debug("SSE stream closed with error", ex));
        return emitter;
    }

    private void runSseStream(SseEmitter emitter, Runnable streamTask) {
        streamExecutor.execute(() -> {
            try {
                streamTask.run();
                emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                emitter.complete();
            } catch (UncheckedIOException ex) {
                log.debug("Client disconnected during SSE stream", ex);
                emitter.complete();
            } catch (Exception ex) {
                log.error("Failed to stream SSE response", ex);
                try {
                    emitter.send(SseEmitter.event().name("error").data("Stream error", MediaType.TEXT_PLAIN));
                    emitter.complete();
                } catch (IOException sendEx) {
                    emitter.completeWithError(ex);
                }
            }
        });
    }
}
