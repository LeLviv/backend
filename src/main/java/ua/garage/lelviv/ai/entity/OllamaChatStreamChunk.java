package ua.garage.lelviv.ai.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

public record OllamaChatStreamChunk(Message message, Boolean done) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(String role, String content) {}
}
