package ua.garage.lelviv.ai.client;

import ua.garage.lelviv.ai.entity.ChatResponse;

import java.util.function.Consumer;

public interface AiClient {
    ChatResponse ask(String query);
    void askStream(String query, Consumer<String> onChunk);
}
