package ua.garage.lelviv.ai.client;

import java.util.function.Consumer;
import ua.garage.lelviv.ai.entity.ChatResponse;

public interface AiClient {
    ChatResponse ask(String query);

    void askStream(String query, Consumer<String> onChunk);
}
