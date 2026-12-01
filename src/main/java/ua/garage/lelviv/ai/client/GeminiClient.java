package ua.garage.lelviv.ai.client;

import com.google.genai.Client;
import com.google.genai.gaos.models.interactions.*;
import com.google.genai.gaos.models.operations.CreateInteractionRequestBody;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.exception.AiServiceUnavailableException;

@Slf4j
@RequiredArgsConstructor
public class GeminiClient implements AiClient {

    private final Client client;

    public ChatResponse ask(String query) {
        try {
            CreateModelInteraction params = CreateModelInteraction.builder()
                    .model(Model.GEMINI35_FLASH_LITE)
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
}
