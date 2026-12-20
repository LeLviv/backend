package ua.garage.lelviv.ai.service;

import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.ai.client.AiClient;
import ua.garage.lelviv.ai.entity.ChatResponse;

@Service
@RequiredArgsConstructor
public class AiService {

    private final AiClient aiClient;

    public ChatResponse ask(String userPrompt) {
        return aiClient.ask(null, userPrompt);
    }

    public ChatResponse ask(String systemPrompt, String userPrompt) {
        return aiClient.ask(systemPrompt, userPrompt);
    }

    public void askStream(String userPrompt, Consumer<String> onChunk) {
        aiClient.askStream(null, userPrompt, onChunk);
    }

    public void askStream(String systemPrompt, String userPrompt, Consumer<String> onChunk) {
        aiClient.askStream(systemPrompt, userPrompt, onChunk);
    }
}
