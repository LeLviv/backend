package ua.garage.lelviv.ai.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.ai.config.OllamaProviderProperties;
import ua.garage.lelviv.ai.entity.ChatResponse;
import ua.garage.lelviv.ai.entity.OllamaChatRequest;
import ua.garage.lelviv.ai.entity.OllamaChatStreamChunk;
import ua.garage.lelviv.ai.exception.AiServiceUnavailableException;

@Slf4j
@Builder
@RequiredArgsConstructor
public class OllamaAiClient implements AiClient {

    private final RestClient ollamaRestClient;
    private final ObjectMapper objectMapper;
    private final OllamaProviderProperties properties;

    @Override
    public ChatResponse ask(String userPrompt) {
        StringBuilder fullResponse = new StringBuilder();
        askStream(null, userPrompt, fullResponse::append);
        return new ChatResponse(fullResponse.toString());
    }

    @Override
    public ChatResponse ask(String systemPrompt, String userPrompt) {
        StringBuilder fullResponse = new StringBuilder();
        askStream(systemPrompt, userPrompt, fullResponse::append);
        return new ChatResponse(fullResponse.toString());
    }

    @Override
    public void askStream(String userPrompt, Consumer<String> onChunk) {
        askStream(null, userPrompt, onChunk);
    }

    @Override
    public void askStream(String systemPrompt, String userPrompt, Consumer<String> onChunk) {
        List<OllamaChatRequest.Message> messages = new ArrayList<>(2);
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(OllamaChatRequest.Message.builder()
                    .role("system")
                    .content(systemPrompt)
                    .build());
        }
        messages.add(OllamaChatRequest.Message.builder()
                .role("user")
                .content(userPrompt)
                .build());

        OllamaChatRequest payload = OllamaChatRequest.builder().model(properties.model()).messages(messages).stream(
                        true)
                .think(properties.generation().thinkingEnabled())
                .options(OllamaChatRequest.Options.builder()
                        .temperature(properties.generation().temperature())
                        .numPredict(properties.generation().maxOutputTokens())
                        .build())
                .build();

        ollamaRestClient
                .post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .exchange((_, response) -> {
                    readStream(response.getBody(), onChunk);
                    return null;
                });
    }

    private void readStream(InputStream body, Consumer<String> onChunk) {
        if (body == null) {
            log.error("Empty response body from Ollama");
            throw new AiServiceUnavailableException();
        }

        try (InputStream stream = body;
                BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                OllamaChatStreamChunk chunk = objectMapper.readValue(line, OllamaChatStreamChunk.class);

                if (chunk.message() != null
                        && chunk.message().content() != null
                        && !chunk.message().content().isEmpty()) {
                    onChunk.accept(chunk.message().content());
                }

                if (chunk.done()) {
                    break;
                }
            }
        } catch (IOException ex) {
            log.error("Error while reading Ollama stream", ex);
            throw new AiServiceUnavailableException();
        }
    }
}
