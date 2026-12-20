package ua.garage.lelviv.ai.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.io.UncheckedIOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ua.garage.lelviv.ai.entity.ChatResponse;

@Slf4j
@RequiredArgsConstructor
public class FallbackAiClient implements AiClient {

    private final AiClient primary;
    private final AiClient fallback;
    private final CircuitBreaker circuitBreaker;

    @Override
    public ChatResponse ask(String userPrompt) {
        return ask(null, userPrompt);
    }

    @Override
    public ChatResponse ask(String systemPrompt, String userPrompt) {
        try {
            return circuitBreaker.executeSupplier(
                    () -> systemPrompt == null ? primary.ask(userPrompt) : primary.ask(systemPrompt, userPrompt));
        } catch (CallNotPermittedException ex) {
            log.warn("Primary AI circuit breaker is open, falling back to Gemini");
            return systemPrompt == null ? fallback.ask(userPrompt) : fallback.ask(systemPrompt, userPrompt);
        } catch (RuntimeException ex) {
            log.warn("Primary AI client failed ({}), falling back to Gemini", ex.getMessage());
            return systemPrompt == null ? fallback.ask(userPrompt) : fallback.ask(systemPrompt, userPrompt);
        }
    }

    @Override
    public void askStream(String userPrompt, Consumer<String> onChunk) {
        askStream(null, userPrompt, onChunk);
    }

    @Override
    public void askStream(String systemPrompt, String userPrompt, Consumer<String> onChunk) {
        AtomicBoolean emitted = new AtomicBoolean(false);
        Consumer<String> trackingConsumer = chunk -> {
            emitted.set(true);
            onChunk.accept(chunk);
        };

        try {
            circuitBreaker.executeRunnable(() -> {
                if (systemPrompt == null) {
                    primary.askStream(userPrompt, trackingConsumer);
                } else {
                    primary.askStream(systemPrompt, userPrompt, trackingConsumer);
                }
            });
        } catch (CallNotPermittedException ex) {
            log.warn("Primary AI circuit breaker is open, falling back to Gemini stream");
            callFallbackStream(systemPrompt, userPrompt, onChunk);
        } catch (UncheckedIOException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (emitted.get()) {
                log.error("Primary AI stream failed after emitting chunks; cannot safely fallback", ex);
                throw ex;
            }
            log.warn("Primary AI stream failed before emitting chunks ({}), falling back to Gemini", ex.getMessage());
            callFallbackStream(systemPrompt, userPrompt, onChunk);
        }
    }

    private void callFallbackStream(String systemPrompt, String userPrompt, Consumer<String> onChunk) {
        if (systemPrompt == null) {
            fallback.askStream(userPrompt, onChunk);
        } else {
            fallback.askStream(systemPrompt, userPrompt, onChunk);
        }
    }
}
