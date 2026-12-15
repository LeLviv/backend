package ua.garage.lelviv.ai.client;

import com.google.genai.Client;
import com.google.genai.gaos.models.interactions.*;
import com.google.genai.gaos.models.operations.CreateInteractionRequestBody;
import com.google.genai.gaos.models.operations.CreateInteractionResponse;
import com.google.genai.gaos.utils.EventStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ua.garage.lelviv.ai.config.GeminiProviderProperties;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.exception.AiServiceUnavailableException;

import java.io.UncheckedIOException;
import java.util.function.Consumer;

@Slf4j
@RequiredArgsConstructor
public class GeminiClient implements AiClient {

    private final Client client;
    private final GeminiProviderProperties properties;

    public ChatResponse ask(String query) {
        try {
            CreateModelInteraction params = CreateModelInteraction.builder()
                    .model(properties.model())
                    .input(InteractionsInput.of(query))
                    .build();

            Interaction interaction = client.interactions
                    .create(CreateInteractionRequestBody.of(params))
                    .interaction()
                    .orElseThrow();

            return new ChatResponse(interaction.outputText().orElse(""));
        } catch (Exception ex) {
            log.error("Failed to get response from Gemini interactions API", ex);
            throw new AiServiceUnavailableException();
        }
    }

    public void askStream(String query, Consumer<String> onChunk) {
        try {
            CreateModelInteraction params = CreateModelInteraction.builder()
                    .model(properties.model())
                    .input(InteractionsInput.of(query))
                    .stream(true)
                    .build();

            CreateInteractionResponse response = client.interactions.create(CreateInteractionRequestBody.of(params));

            try (EventStream<InteractionSSEStreamEvent> stream = response.events()) {
                for (InteractionSSEStreamEvent streamEvent : stream) {
                    InteractionSSEEvent event = streamEvent.data().orElse(null);
                    if (event instanceof StepDelta stepDelta) {
                        StepDeltaData delta = stepDelta.delta().orElse(null);
                        if (delta instanceof TextDelta textDelta) {
                            textDelta.text()
                                    .filter(text -> !text.isEmpty())
                                    .ifPresent(onChunk);
                        }
                    }
                }
            }
        } catch (UncheckedIOException ex) {
            log.debug("Client or stream I/O closed during Gemini stream", ex);
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to get response from Gemini interactions API", ex);
            throw new AiServiceUnavailableException();
        }
    }
}
