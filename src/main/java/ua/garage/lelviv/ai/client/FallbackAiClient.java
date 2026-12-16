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
    public ChatResponse ask(String query) {
        try {
            return circuitBreaker.executeSupplier(() -> primary.ask(query));
        } catch (CallNotPermittedException ex) {
            log.warn("Primary AI circuit breaker is open, falling back to Gemini");
            return fallback.ask(query);
        } catch (RuntimeException ex) {
            log.warn("Primary AI client failed ({}), falling back to Gemini", ex.getMessage());
            return fallback.ask(query);
        }
    }

    @Override
    public void askStream(String query, Consumer<String> onChunk) {
        AtomicBoolean emitted = new AtomicBoolean(false);
        Consumer<String> trackingConsumer = chunk -> {
            emitted.set(true);
            onChunk.accept(chunk);
        };

        try {
            circuitBreaker.executeRunnable(() -> primary.askStream(query, trackingConsumer));
        } catch (CallNotPermittedException ex) {
            log.warn("Primary AI circuit breaker is open, falling back to Gemini stream");
            fallback.askStream(query, onChunk);
        } catch (UncheckedIOException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            if (emitted.get()) {
                log.error("Primary AI stream failed after emitting chunks; cannot safely fallback", ex);
                throw ex;
            }
            log.warn("Primary AI stream failed before emitting chunks ({}), falling back to Gemini", ex.getMessage());
            fallback.askStream(query, onChunk);
        }
    }
}
