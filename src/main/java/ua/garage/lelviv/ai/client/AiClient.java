package ua.garage.lelviv.ai.client;

import java.util.function.Consumer;
import ua.garage.lelviv.ai.entity.ChatResponse;

public interface AiClient {
    ChatResponse ask(String userPrompt);

    ChatResponse ask(String systemPrompt, String userPrompt);

    void askStream(String userPrompt, Consumer<String> onChunk);

    void askStream(String systemPrompt, String userPrompt, Consumer<String> onChunk);
}
