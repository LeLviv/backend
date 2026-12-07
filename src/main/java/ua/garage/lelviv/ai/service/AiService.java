package ua.garage.lelviv.ai.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ua.garage.lelviv.ai.client.AiClient;
import ua.garage.lelviv.ai.entity.ChatResponse;

import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class AiService {

    private final AiClient aiClient;

    public ChatResponse ask(String request) {
        return aiClient.ask(request);
    }
    public void askStream(String request, Consumer<String> onChunk) {
        aiClient.askStream(request, onChunk);
    }

}
