package ua.garage.lelviv.ai.client;

import com.google.genai.Client;
import com.google.genai.gaos.models.interactions.*;
import com.google.genai.gaos.models.operations.CreateInteractionRequestBody;
import com.google.genai.gaos.models.operations.CreateInteractionResponse;
import com.google.genai.gaos.utils.EventStream;
import java.io.UncheckedIOException;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ua.garage.lelviv.ai.config.GeminiProviderProperties;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.exception.AiServiceUnavailableException;

@Slf4j
@RequiredArgsConstructor
public class GeminiClient implements AiClient {

    private final Client client;
    private final GeminiProviderProperties properties;

    @Override
    public ChatResponse ask(String userPrompt) {
        return ask(null, userPrompt);
    }

    @Override
    public ChatResponse ask(String systemPrompt, String userPrompt) {
        try {
            CreateModelInteraction.Builder paramsBuilder =
                    CreateModelInteraction.builder().model(properties.model()).input(InteractionsInput.of(userPrompt));

            if (systemPrompt != null && !systemPrompt.isBlank()) {
                paramsBuilder.systemInstruction(systemPrompt);
            }

            Interaction interaction = client.interactions
                    .create(CreateInteractionRequestBody.of(paramsBuilder.build()))
                    .interaction()
                    .orElseThrow();

            return new ChatResponse(interaction.outputText().orElse(""));
        } catch (Exception ex) {
            log.error("Failed to get response from Gemini interactions API", ex);
            throw new AiServiceUnavailableException();
        }
    }

    @Override
    public void askStream(String userPrompt, Consumer<String> onChunk) {
        askStream(null, userPrompt, onChunk);
    }

    @Override
    public void askStream(String systemPrompt, String userPrompt, Consumer<String> onChunk) {
        try {
            CreateModelInteraction.Builder paramsBuilder =
                    CreateModelInteraction.builder()
                            .model(properties.model())
                            .input(InteractionsInput.of(userPrompt))
                            .stream(true);

            if (systemPrompt != null && !systemPrompt.isBlank()) {
                paramsBuilder.systemInstruction(systemPrompt);
            }

            CreateInteractionResponse response =
                    client.interactions.create(CreateInteractionRequestBody.of(paramsBuilder.build()));

            try (EventStream<InteractionSSEStreamEvent> stream = response.events()) {
                for (InteractionSSEStreamEvent streamEvent : stream) {
                    InteractionSSEEvent event = streamEvent.data().orElse(null);
                    if (event instanceof StepDelta stepDelta) {
                        StepDeltaData delta = stepDelta.delta().orElse(null);
                        if (delta instanceof TextDelta textDelta) {
                            textDelta.text().filter(text -> !text.isEmpty()).ifPresent(onChunk);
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
