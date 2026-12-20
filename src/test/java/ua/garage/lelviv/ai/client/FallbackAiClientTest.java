package ua.garage.lelviv.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.exception.AiServiceUnavailableException;

@ExtendWith(MockitoExtension.class)
class FallbackAiClientTest {

    @Mock
    private AiClient primary;

    @Mock
    private AiClient fallback;

    private CircuitBreaker circuitBreaker;
    private FallbackAiClient client;

    @BeforeEach
    void setUp() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(60))
                .ignoreExceptions(UncheckedIOException.class)
                .build();
        circuitBreaker = CircuitBreaker.of("ai-ollama-primary-test", config);
        client = new FallbackAiClient(primary, fallback, circuitBreaker);
    }

    @Test
    void ask_returnsPrimaryResponse_whenPrimarySucceeds() {
        when(primary.ask("hello")).thenReturn(new ChatResponse("from-ollama"));

        ChatResponse response = client.ask("hello");

        assertThat(response.reply()).isEqualTo("from-ollama");
        verify(fallback, never()).ask(any());
    }

    @Test
    void ask_fallsBackToGemini_whenPrimaryFails() {
        when(primary.ask("hello")).thenThrow(new AiServiceUnavailableException());
        when(fallback.ask("hello")).thenReturn(new ChatResponse("from-gemini"));

        ChatResponse response = client.ask("hello");

        assertThat(response.reply()).isEqualTo("from-gemini");
        verify(fallback).ask("hello");
    }

    @Test
    void ask_skipsPrimary_whenCircuitBreakerIsOpen() {
        when(primary.ask("q1")).thenThrow(new AiServiceUnavailableException());
        when(primary.ask("q2")).thenThrow(new AiServiceUnavailableException());
        when(fallback.ask(any())).thenReturn(new ChatResponse("from-gemini"));

        client.ask("q1");
        client.ask("q2");
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        ChatResponse response = client.ask("q3");

        assertThat(response.reply()).isEqualTo("from-gemini");
        verify(primary, never()).ask("q3");
    }

    @Test
    void askStream_fallsBackToGemini_whenPrimaryFailsBeforeEmittingChunks() {
        doThrow(new AiServiceUnavailableException()).when(primary).askStream(eq("hello"), any());
        doAnswer(invocation -> {
                    Consumer<String> consumer = invocation.getArgument(1);
                    consumer.accept("gem");
                    consumer.accept("ini");
                    return null;
                })
                .when(fallback)
                .askStream(eq("hello"), any());

        List<String> chunks = new ArrayList<>();
        client.askStream("hello", chunks::add);

        assertThat(chunks).containsExactly("gem", "ini");
    }

    @Test
    void askStream_rethrowsWithoutFallback_whenPrimaryFailsAfterEmittingChunk() {
        doAnswer(invocation -> {
                    Consumer<String> consumer = invocation.getArgument(1);
                    consumer.accept("partial");
                    throw new AiServiceUnavailableException();
                })
                .when(primary)
                .askStream(eq("hello"), any());

        List<String> chunks = new ArrayList<>();
        assertThatThrownBy(() -> client.askStream("hello", chunks::add))
                .isInstanceOf(AiServiceUnavailableException.class);

        assertThat(chunks).containsExactly("partial");
        verify(fallback, never()).askStream(any(), any());
    }

    @Test
    void askStream_doesNotFallbackOrTripBreaker_whenClientDisconnects() {
        doThrow(new UncheckedIOException(new IOException("broken pipe")))
                .when(primary)
                .askStream(eq("hello"), any());

        assertThatThrownBy(() -> client.askStream("hello", chunk -> {})).isInstanceOf(UncheckedIOException.class);

        verify(fallback, never()).askStream(any(), any());
        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isZero();
    }
}
